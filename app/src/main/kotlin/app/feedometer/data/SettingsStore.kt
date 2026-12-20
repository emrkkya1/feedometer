package app.feedometer.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import app.feedometer.core.rules.FocusSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import java.io.IOException

private val Context.preferences by preferencesDataStore("settings", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

data class AppSettings(val disclosed: Boolean = false, val focusPackages: Set<String> = emptySet(), val focusBoot: String = "", val focusEnd: Long = 0, val automaticUpdates: Boolean = true, val loaded: Boolean = false) {
    fun focus(boot: String, elapsed: Long): FocusSession? =
        FocusSession(focusPackages, focusBoot, focusEnd).takeIf { it.bootId == boot && it.untilElapsedMillis > elapsed }
}

class SettingsStore(private val context: Context, scope: CoroutineScope) {
    private val disclosed = booleanPreferencesKey("accessibility_disclosure_v1")
    private val focusPackages = stringSetPreferencesKey("focus_packages")
    private val focusBoot = stringPreferencesKey("focus_boot")
    private val focusEnd = longPreferencesKey("focus_end_elapsed")
    private val automaticUpdates = booleanPreferencesKey("automatic_updates")
    val state = context.preferences.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { p -> AppSettings(p[disclosed] ?: false, p[focusPackages].orEmpty(), p[focusBoot].orEmpty(), p[focusEnd] ?: 0, p[automaticUpdates] ?: true, loaded = true) }
        .stateIn(scope, SharingStarted.Eagerly, AppSettings())

    suspend fun acceptDisclosure() { context.preferences.edit { it[disclosed] = true } }
    suspend fun setAutomaticUpdates(value: Boolean) { context.preferences.edit { it[automaticUpdates] = value } }
    suspend fun startFocus(packages: Set<String>, minutes: Int, boot: String) {
        require(packages.isNotEmpty() && minutes in 1..480)
        context.preferences.edit { p -> p[focusPackages] = packages; p[focusBoot] = boot; p[focusEnd] = SystemClock.elapsedRealtime() + minutes * 60_000L }
    }
    suspend fun endFocus() { context.preferences.edit { it[focusEnd] = 0 } }
}

private val processBootFallback = java.util.UUID.randomUUID().toString()
fun Context.bootId(): String = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)
    .takeIf { it >= 0 }?.toString() ?: processBootFallback
