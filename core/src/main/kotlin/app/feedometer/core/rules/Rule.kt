package app.feedometer.core.rules

import app.feedometer.core.model.Feature
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

data class Scope(val packageName: String, val feature: Feature? = null) {
    init { require(packageName.isNotBlank()) }
}

/** Overnight windows belong to their start day. End is exclusive. Equal times mean a full day. */
data class Schedule(
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val start: LocalTime = LocalTime.MIDNIGHT,
    val end: LocalTime = LocalTime.MIDNIGHT,
) {
    init { require(days.isNotEmpty()) }

    fun contains(now: ZonedDateTime): Boolean {
        val time = now.toLocalTime()
        return when {
            start == end -> {
                val ownerDay = if (time < start) now.minusDays(1).dayOfWeek else now.dayOfWeek
                ownerDay in days
            }
            start < end -> now.dayOfWeek in days && time >= start && time < end
            time >= start -> now.dayOfWeek in days
            time < end -> now.minusDays(1).dayOfWeek in days
            else -> false
        }
    }
}

enum class Mode { UNLIMITED, BLOCK, DAILY_TIME, HOURLY_TIME, SESSION_TIME, DAILY_OPENS, DAILY_ITEMS, DM_ONLY, SINGLE_REEL, OPEN_DELAY, SESSION_ITEMS }

data class Rule(
    val id: String,
    val scope: Scope,
    val mode: Mode,
    val limit: Long = 0,
    val enabled: Boolean = true,
    val schedules: List<Schedule> = emptyList(),
    val exemptDm: Boolean = false,
    val entryId: String = "",
) {
    init {
        require(id.isNotBlank())
        require(limit >= 0)
        require(mode !in setOf(Mode.DM_ONLY, Mode.SINGLE_REEL) || scope.feature == Feature.REEL_VIEWER)
        require(mode != Mode.DAILY_OPENS || scope.feature == null)
        require(mode != Mode.SESSION_ITEMS || scope.feature == Feature.REEL_VIEWER)
        require(!exemptDm || (scope.feature == Feature.REEL_VIEWER && mode in setOf(Mode.BLOCK, Mode.DAILY_ITEMS, Mode.SESSION_ITEMS)))
    }

    fun activeAt(now: ZonedDateTime) = enabled && (schedules.isEmpty() || schedules.any { it.contains(now) })
}

data class Usage(
    val dailyMillis: Long = 0,
    val hourlyMillis: Long = 0,
    val sessionMillis: Long = 0,
    val dailyOpens: Long = 0,
    val dailyItems: Long = 0,
    val sessionItems: Long = 0,
    val dailyDmItems: Long = 0,
    val sessionDmItems: Long = 0,
) {
    init { require(listOf(dailyMillis, hourlyMillis, sessionMillis, dailyOpens, dailyItems, sessionItems, dailyDmItems, sessionDmItems).all { it >= 0 }) }
}

/** Same-boot elapsed time only. A restored pause must be revalidated, never blindly deserialized. */
data class RulePause(val ruleId: String, val bootId: String, val untilElapsedMillis: Long)

data class FocusSession(val packages: Set<String>, val bootId: String, val untilElapsedMillis: Long)
