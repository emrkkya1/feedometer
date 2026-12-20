package app.feedometer.data

import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.room.withTransaction
import app.feedometer.core.rules.Scope
import app.feedometer.core.tracking.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class InstalledApp(val packageName: String, val label: String)

class AppRepository(private val context: Context, scope: CoroutineScope) {
    val database = Room.databaseBuilder(context, FeedometerDatabase::class.java, "feedometer.db").addMigrations(MIGRATION_1_2).build()
    val dao = database.dao()
    val rules = MutableStateFlow<List<RuleEntity>>(emptyList())
    val groups = MutableStateFlow<List<RuleGroupWithLimits>>(emptyList())
    val apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val ready = CompletableDeferred<Unit>()
    val health = MutableStateFlow(ServiceHealth())
    val protectedPackages = MutableStateFlow<Set<String>>(emptySet())

    init {
        scope.launch {
            try {
                refreshApps()
                dao.observeGroups().collect {
                    groups.value = it
                    rules.value = it.flatMap { group -> group.limits }
                    ready.complete(Unit)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                ready.completeExceptionally(error)
                health.value = ServiceHealth(error = "storage")
            }
        }
    }

    suspend fun refreshApps() = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val home = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        val dialer = context.getSystemService(android.telecom.TelecomManager::class.java)?.defaultDialerPackage
        val protected = setOfNotNull(context.packageName, home, dialer, "com.android.settings", "com.android.systemui", "com.android.permissioncontroller", "com.google.android.permissioncontroller")
        protectedPackages.value = protected
        apps.value = context.packageManager.queryIntentActivities(intent, 0)
            .map { InstalledApp(it.activityInfo.packageName, it.loadLabel(context.packageManager).toString()) }
            .filterNot { it.packageName in protected }
            .distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    suspend fun record(update: TrackingUpdate, zone: ZoneId) {
        if (update.segments.isEmpty()) return
        database.withTransaction {
            update.segments.flatMap { CalendarBuckets.split(it, zone) }.forEach { b ->
                add(UsageEntity(b.scope.packageName, b.scope.feature?.name.orEmpty(), b.localDate, b.hourStart.toEpochMilli(), millis = b.durationMillis))
            }
        }
    }

    suspend fun event(scope: Scope, now: Instant, zone: ZoneId, opens: Long = 0, items: Long = 0, blocked: Long = 0, dmItems: Long = 0) {
        val local = now.atZone(zone)
        database.withTransaction { add(UsageEntity(scope.packageName, scope.feature?.name.orEmpty(), local.toLocalDate().toString(), local.truncatedTo(ChronoUnit.HOURS).toInstant().toEpochMilli(), opens = opens, items = items, blocked = blocked, dmItems = dmItems)) }
    }

    private suspend fun add(row: UsageEntity) {
        dao.ensureBucket(row.copy(millis = 0, opens = 0, items = 0, blocked = 0, dmItems = 0))
        dao.increment(row.packageName, row.feature, row.day, row.hourStart, row.millis, row.opens, row.items, row.blocked, row.dmItems)
    }
}

data class ServiceHealth(val connected: Boolean = false, val error: String? = null, val lastObservationElapsed: Long = 0, val activePackage: String? = null, val blockedRuleIds: Set<String> = emptySet())
