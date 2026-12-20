package app.feedometer.data

import androidx.room.*
import app.feedometer.core.model.Feature
import app.feedometer.core.rules.*
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalTime
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val packageName: String,
    val feature: String?,
    val mode: String,
    val limit: Long,
    val enabled: Boolean,
    val schedules: String,
    val pauseBoot: String = "",
    val pauseUntil: Long = 0,
    @ColumnInfo(defaultValue = "''") val groupId: String = "",
    @ColumnInfo(defaultValue = "''") val entryId: String = "",
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    @ColumnInfo(defaultValue = "0") val exemptDm: Boolean = false,
) {
    fun domain() = Rule(id, Scope(packageName, feature?.let(Feature::valueOf)), Mode.valueOf(mode), limit, enabled, ScheduleCodec.decode(schedules), exemptDm, entryId)
    companion object {
        fun from(rule: Rule, title: String) = RuleEntity(rule.id, title, rule.scope.packageName, rule.scope.feature?.name, rule.mode.name, rule.limit, rule.enabled, ScheduleCodec.encode(rule.schedules), exemptDm = rule.exemptDm, entryId = rule.entryId)
    }
}

@Entity(tableName = "rule_groups")
data class RuleGroupEntity(@PrimaryKey val id: String, val title: String, val iconKey: String,
    val enabled: Boolean, val schedules: String, val pauseBoot: String = "", val pauseUntil: Long = 0)

data class RuleGroupWithLimits(@Embedded val group: RuleGroupEntity,
    @Relation(parentColumn = "id", entityColumn = "groupId") val limits: List<RuleEntity>)

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS rule_groups (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, iconKey TEXT NOT NULL, enabled INTEGER NOT NULL, schedules TEXT NOT NULL, pauseBoot TEXT NOT NULL, pauseUntil INTEGER NOT NULL)")
        db.execSQL("ALTER TABLE rules ADD COLUMN groupId TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE rules ADD COLUMN entryId TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE rules ADD COLUMN position INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE rules ADD COLUMN exemptDm INTEGER NOT NULL DEFAULT 0")
        db.execSQL("INSERT INTO rule_groups SELECT id, title, 'target', enabled, schedules, pauseBoot, pauseUntil FROM rules")
        db.execSQL("UPDATE rules SET groupId = id, entryId = id")
        db.execSQL("ALTER TABLE usage ADD COLUMN dmItems INTEGER NOT NULL DEFAULT 0")
    }
}

/** Versioned, explicitly parsed format; no reflection or stored Kotlin class names. */
object ScheduleCodec {
    fun encode(schedules: List<Schedule>): String = JSONObject().put("version", 1).put("windows", JSONArray().apply {
        schedules.forEach { s -> put(JSONObject().put("days", JSONArray(s.days.map { it.value })).put("start", s.start.toString()).put("end", s.end.toString())) }
    }).toString()

    fun decode(value: String): List<Schedule> {
        val json = JSONObject(value)
        require(json.getInt("version") == 1)
        val windows = json.getJSONArray("windows")
        require(windows.length() <= 32)
        return List(windows.length()) { i ->
            val window = windows.getJSONObject(i)
            val days = window.getJSONArray("days")
            Schedule((0 until days.length()).map { DayOfWeek.of(days.getInt(it)) }.toSet(), LocalTime.parse(window.getString("start")), LocalTime.parse(window.getString("end")))
        }
    }
}

@Entity(tableName = "usage", primaryKeys = ["packageName", "feature", "day", "hourStart"])
data class UsageEntity(
    val packageName: String,
    val feature: String,
    val day: String,
    val hourStart: Long,
    val millis: Long = 0,
    val opens: Long = 0,
    val items: Long = 0,
    val blocked: Long = 0,
    @ColumnInfo(defaultValue = "0") val dmItems: Long = 0,
)

@Dao
interface FeedometerDao {
    @Query("SELECT * FROM rules ORDER BY title COLLATE NOCASE, id") fun observeRules(): Flow<List<RuleEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertRule(rule: RuleEntity)
    @Transaction suspend fun saveRule(rule: RuleEntity) {
        if (rule.groupId.isEmpty()) {
            insertGroup(RuleGroupEntity(rule.id, rule.title, "target", rule.enabled, rule.schedules, rule.pauseBoot, rule.pauseUntil))
            insertRule(rule.copy(groupId = rule.id, entryId = rule.id))
        } else insertRule(rule)
    }
    @Transaction @Query("SELECT * FROM rule_groups ORDER BY title COLLATE NOCASE, id") fun observeGroups(): Flow<List<RuleGroupWithLimits>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertGroup(group: RuleGroupEntity)
    @Query("DELETE FROM rules WHERE groupId = :id") suspend fun deleteGroupLimits(id: String)
    @Query("DELETE FROM rule_groups WHERE id = :id") suspend fun deleteGroupRow(id: String)
    @Transaction suspend fun saveGroup(group: RuleGroupEntity, limits: List<RuleEntity>) {
        require(group.title.isNotBlank() && limits.isNotEmpty())
        ScheduleCodec.decode(group.schedules)
        val normalized = limits.map { it.copy(groupId = group.id, enabled = group.enabled, schedules = group.schedules, pauseBoot = group.pauseBoot, pauseUntil = group.pauseUntil) }
        normalized.forEach { it.domain() }
        require(normalized.map { it.id }.distinct().size == normalized.size)
        insertGroup(group); deleteGroupLimits(group.id)
        normalized.forEach { insertRule(it) }
    }
    @Transaction suspend fun deleteGroup(id: String) { deleteGroupLimits(id); deleteGroupRow(id) }
    @Query("UPDATE rule_groups SET enabled = :enabled WHERE id = :id") suspend fun setGroupEnabledRow(id: String, enabled: Boolean)
    @Query("UPDATE rules SET enabled = :enabled WHERE groupId = :id") suspend fun setGroupLimitsEnabled(id: String, enabled: Boolean)
    @Transaction suspend fun setGroupEnabled(id: String, enabled: Boolean) { setGroupEnabledRow(id, enabled); setGroupLimitsEnabled(id, enabled) }
    @Query("UPDATE rule_groups SET pauseBoot = :boot, pauseUntil = :until WHERE id = :id") suspend fun pauseGroupRow(id: String, boot: String, until: Long)
    @Query("UPDATE rules SET pauseBoot = :boot, pauseUntil = :until WHERE groupId = :id") suspend fun pauseGroupLimits(id: String, boot: String, until: Long)
    @Transaction suspend fun pauseGroup(id: String, boot: String, until: Long) { pauseGroupRow(id, boot, until); pauseGroupLimits(id, boot, until) }
    @Query("DELETE FROM rules WHERE id = :id") suspend fun deleteRule(id: String)
    @Query("UPDATE rules SET enabled = :enabled WHERE id = :id") suspend fun setEnabled(id: String, enabled: Boolean)
    @Query("UPDATE rules SET pauseBoot = :boot, pauseUntil = :until WHERE id = :id") suspend fun pause(id: String, boot: String, until: Long)
    @Query("SELECT * FROM usage WHERE day >= :since ORDER BY day, packageName") fun observeHistory(since: String): Flow<List<UsageEntity>>
    @Query("SELECT * FROM usage WHERE day = :day AND packageName = :pkg") suspend fun usage(day: String, pkg: String): List<UsageEntity>
    @Query("SELECT * FROM usage WHERE day = :day") suspend fun allUsage(day: String): List<UsageEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun ensureBucket(bucket: UsageEntity)
    @Query("UPDATE usage SET millis = millis + :millis, opens = opens + :opens, items = items + :items, blocked = blocked + :blocked, dmItems = dmItems + :dmItems WHERE packageName = :pkg AND feature = :feature AND day = :day AND hourStart = :hour")
    suspend fun increment(pkg: String, feature: String, day: String, hour: Long, millis: Long, opens: Long, items: Long, blocked: Long, dmItems: Long = 0)
    @Query("DELETE FROM usage") suspend fun eraseHistory()
}

@Database(entities = [RuleEntity::class, RuleGroupEntity::class, UsageEntity::class], version = 2, exportSchema = true)
abstract class FeedometerDatabase : RoomDatabase() {
    abstract fun dao(): FeedometerDao
}
