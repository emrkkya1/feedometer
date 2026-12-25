package app.feedometer.core.strict

enum class StrictDuration { TIMED, UNTIL_UNLOCKED, SCHEDULES }
enum class StrictUnlock { NONE, COOLDOWN, PIN, CHARGER }
enum class LockedAction { EDIT_RULES, TOGGLE_PAUSE, END_FOCUS, ERASE_HISTORY }

/** Persist remaining time, not wall deadlines: changing the date never shortens a lock.
 * Across reboot, resume the last checkpoint (at most the checkpoint interval longer).
 * A reboot during emergency recovery resumes its wait, never traps recovery. */
data class StrictCountdown(val remaining: Long, val boot: String, val anchor: Long) {
    fun left(now: Long, currentBoot: String): Long =
        if (boot != currentBoot) remaining else (remaining - (now - anchor).coerceAtLeast(0)).coerceAtLeast(0)
    fun checkpoint(now: Long, currentBoot: String) = StrictCountdown(left(now, currentBoot), currentBoot, now)
}

data class StrictState(
    val loaded: Boolean = false,
    val enabled: Boolean = false,
    val duration: StrictDuration = StrictDuration.TIMED,
    val unlock: StrictUnlock = StrictUnlock.NONE,
    val timer: StrictCountdown = StrictCountdown(0, "", 0),
    val cooldownMinutes: Int = 5,
    val cooldown: StrictCountdown? = null,
    val emergency: StrictCountdown? = null,
    val actions: Set<LockedAction> = LockedAction.entries.toSet(),
    val pinSalt: String = "",
    val pinHash: String = "",
    val failedPins: Int = 0,
    val pinRetry: StrictCountdown? = null,
) {
    fun durationReady(now: Long, boot: String, schedulesActive: Boolean) = when (duration) {
        StrictDuration.TIMED -> timer.left(now, boot) == 0L
        StrictDuration.SCHEDULES -> !schedulesActive
        StrictDuration.UNTIL_UNLOCKED -> true
    }
    fun locked(now: Long, boot: String, schedulesActive: Boolean) = enabled &&
        (duration == StrictDuration.UNTIL_UNLOCKED || !durationReady(now, boot, schedulesActive) || unlock != StrictUnlock.NONE)
    fun blocks(action: LockedAction, now: Long, boot: String, schedulesActive: Boolean) = !loaded ||
        (action in actions && locked(now, boot, schedulesActive))
}
