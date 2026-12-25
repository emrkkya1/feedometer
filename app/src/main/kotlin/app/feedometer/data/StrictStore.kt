package app.feedometer.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import app.feedometer.core.strict.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import java.time.ZonedDateTime

private val corruptionLock = """{"enabled":true,"duration":"UNTIL_UNLOCKED","unlock":"COOLDOWN","timer":{"remaining":0,"boot":"","anchor":0},"cooldownMinutes":5,"actions":["EDIT_RULES","TOGGLE_PAUSE","END_FOCUS","ERASE_HISTORY"],"salt":"","hash":"","failedPins":0}"""
private val Context.strictPreferences by preferencesDataStore("strict_mode", corruptionHandler = ReplaceFileCorruptionHandler {
    preferencesOf(stringPreferencesKey("state_v1") to corruptionLock)
})

/** One mutation gate serializes activation/unlock and protected in-app changes.
 * Corruption/storage errors fail closed for edits, not for emergency system controls. */
class StrictStore(private val context: Context, private val repository: AppRepository, scope: CoroutineScope) {
    private val key = stringPreferencesKey("state_v1")
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(StrictState())
    val state = mutable.asStateFlow()
    private var lastCheckpoint = 0L
    init {
        scope.launch {
            try {
                val raw = context.strictPreferences.data.first()[key]
                mutable.value = raw?.let(::decode) ?: StrictState(loaded = true)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { mutable.value = StrictState(loaded = true, enabled = true, duration = StrictDuration.UNTIL_UNLOCKED, unlock = StrictUnlock.COOLDOWN) }
        }
    }
    fun schedulesActive(): Boolean = repository.groups.value.any { bundle ->
        val g = bundle.group
        g.enabled && !(g.pauseBoot == context.bootId() && g.pauseUntil > SystemClock.elapsedRealtime()) &&
            runCatching { ScheduleCodec.decode(g.schedules).let { windows -> windows.isNotEmpty() && windows.any { it.contains(ZonedDateTime.now()) } } }.getOrDefault(true)
    }
    private suspend fun loaded(requireRules: Boolean = true) { state.first { it.loaded }; if (requireRules) repository.ready.await() }
    private suspend fun persist(value: StrictState) {
        context.strictPreferences.edit { it[key] = encode(value) }
        mutable.value = value
    }
    suspend fun <T> mutation(action: LockedAction, block: suspend () -> T): T {
        loaded()
        return mutex.withLock {
            check(!state.value.blocks(action, SystemClock.elapsedRealtime(), context.bootId(), schedulesActive())) { "strict_mode" }
            block()
        }
    }
    suspend fun activate(duration: StrictDuration, unlock: StrictUnlock, minutes: Int, cooldownMinutes: Int, actions: Set<LockedAction>, pin: String) {
        loaded()
        mutex.withLock {
            check(!state.value.locked(SystemClock.elapsedRealtime(), context.bootId(), schedulesActive()))
            require(actions.isNotEmpty() && minutes in 1..10080 && cooldownMinutes in 1..1440)
            require(duration != StrictDuration.UNTIL_UNLOCKED || unlock != StrictUnlock.NONE)
            require(duration != StrictDuration.SCHEDULES || schedulesActive())
            require(unlock != StrictUnlock.PIN || pin.matches(Regex("[0-9]{4,12}")))
            val salt = if (unlock == StrictUnlock.PIN) ByteArray(16).also { SecureRandom().nextBytes(it) }.hex() else ""
            val hash = if (unlock == StrictUnlock.PIN) withContext(Dispatchers.Default) { pinHash(pin, salt) } else ""
            persist(StrictState(loaded = true, enabled = true, duration = duration, unlock = unlock,
                timer = StrictCountdown(minutes * 60_000L, context.bootId(), SystemClock.elapsedRealtime()),
                cooldownMinutes = cooldownMinutes, actions = actions, pinSalt = salt, pinHash = hash))
        }
    }
    suspend fun beginRecovery(emergency: Boolean) {
        loaded(requireRules = !emergency)
        mutex.withLock {
            val s = state.value
            if (!s.enabled) return@withLock
            if (emergency && s.emergency == null) persist(s.copy(emergency = StrictCountdown(60_000, context.bootId(), SystemClock.elapsedRealtime())))
            if (!emergency && s.unlock == StrictUnlock.COOLDOWN && s.cooldown == null) persist(s.copy(cooldown = StrictCountdown(s.cooldownMinutes * 60_000L, context.bootId(), SystemClock.elapsedRealtime())))
        }
    }
    suspend fun unlock(pin: String = "", emergency: Boolean = false): Boolean {
        loaded(requireRules = !emergency)
        return mutex.withLock {
            val s = state.value
            if (!s.enabled) return@withLock true
            val now = SystemClock.elapsedRealtime(); val boot = context.bootId()
            if (emergency) {
                if (s.emergency?.left(now, boot) != 0L) return@withLock false
            } else {
                if (!s.durationReady(now, boot, schedulesActive())) return@withLock false
                val allowed = when (s.unlock) {
                    StrictUnlock.NONE -> s.duration != StrictDuration.UNTIL_UNLOCKED
                    StrictUnlock.COOLDOWN -> s.cooldown?.left(now, boot) == 0L
                    StrictUnlock.CHARGER -> context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)?.let { it != 0 } == true
                    StrictUnlock.PIN -> {
                        if ((s.pinRetry?.left(now, boot) ?: 0) > 0) return@withLock false
                        val hash = withContext(Dispatchers.Default) { pinHash(pin, s.pinSalt) }
                        MessageDigest.isEqual(hash.toByteArray(), s.pinHash.toByteArray())
                    }
                }
                if (!allowed) {
                    if (s.unlock == StrictUnlock.PIN) persist(s.copy(failedPins = (s.failedPins + 1).coerceAtMost(5),
                        pinRetry = if (s.failedPins >= 4) StrictCountdown(30_000, boot, now) else null))
                    return@withLock false
                }
            }
            persist(StrictState(loaded = true))
            true
        }
    }
    suspend fun refresh() {
        loaded()
        mutex.withLock {
            val s = state.value
            if (!s.enabled) return@withLock
            val now = SystemClock.elapsedRealtime(); val boot = context.bootId()
            if (!s.locked(now, boot, schedulesActive())) { persist(StrictState(loaded = true)); return@withLock }
            if (now - lastCheckpoint >= 30_000 || s.timer.boot != boot) {
                persist(s.copy(timer = s.timer.checkpoint(now, boot), cooldown = s.cooldown?.checkpoint(now, boot),
                    emergency = s.emergency?.checkpoint(now, boot), pinRetry = s.pinRetry?.checkpoint(now, boot)))
                lastCheckpoint = now
            }
        }
    }
    private fun encode(s: StrictState): String = JSONObject().apply {
        put("enabled", s.enabled); put("duration", s.duration.name); put("unlock", s.unlock.name)
        put("timer", encodeClock(s.timer)); put("cooldownMinutes", s.cooldownMinutes)
        put("cooldown", s.cooldown?.let(::encodeClock)); put("emergency", s.emergency?.let(::encodeClock))
        put("actions", JSONArray(s.actions.map { it.name })); put("salt", s.pinSalt); put("hash", s.pinHash)
        put("failedPins", s.failedPins); put("pinRetry", s.pinRetry?.let(::encodeClock))
    }.toString()
    private fun encodeClock(c: StrictCountdown) = JSONObject().put("remaining", c.remaining).put("boot", c.boot).put("anchor", c.anchor)
    private fun decodeClock(j: JSONObject) = StrictCountdown(j.getLong("remaining").coerceAtLeast(0), j.getString("boot"), j.getLong("anchor"))
    private fun decode(text: String): StrictState {
        val j = JSONObject(text); val actions = j.getJSONArray("actions")
        return StrictState(loaded = true, enabled = j.getBoolean("enabled"), duration = StrictDuration.valueOf(j.getString("duration")),
            unlock = StrictUnlock.valueOf(j.getString("unlock")), timer = decodeClock(j.getJSONObject("timer")), cooldownMinutes = j.getInt("cooldownMinutes"),
            cooldown = j.optJSONObject("cooldown")?.let(::decodeClock), emergency = j.optJSONObject("emergency")?.let(::decodeClock),
            actions = (0 until actions.length()).map { LockedAction.valueOf(actions.getString(it)) }.toSet(), pinSalt = j.getString("salt"), pinHash = j.getString("hash"),
            failedPins = j.optInt("failedPins"), pinRetry = j.optJSONObject("pinRetry")?.let(::decodeClock))
    }
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
    private fun pinHash(pin: String, salt: String): String {
        val bytes = salt.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val spec = PBEKeySpec(pin.toCharArray(), bytes, 120_000, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.hex() } finally { spec.clearPassword() }
    }
}
