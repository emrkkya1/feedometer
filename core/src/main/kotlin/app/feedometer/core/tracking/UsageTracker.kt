package app.feedometer.core.tracking

import app.feedometer.core.model.Feature
import app.feedometer.core.rules.Scope
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class ClockSample(val elapsedMillis: Long, val wall: Instant, val bootId: String)
data class TrackedSurface(val packageName: String, val features: Set<Feature> = emptySet())
data class UsageSegment(val scope: Scope, val start: Instant, val end: Instant) {
    val durationMillis: Long get() = end.toEpochMilli() - start.toEpochMilli()
}
data class TrackingUpdate(val segments: List<UsageSegment>, val openedPackage: String? = null, val clockDiscontinuity: Boolean = false)

/** Single-owner state: platform code serializes observations and commits returned deltas atomically. */
class UsageTracker {
    private var previous: ClockSample? = null
    private var surface: TrackedSurface? = null
    private var appStartedElapsed: Long? = null
    private val featureStartedElapsed = mutableMapOf<Feature, Long>()

    fun update(next: TrackedSurface?, clock: ClockSample): TrackingUpdate {
        val before = previous
        val old = surface
        val continuousClock = before != null && clock.bootId == before.bootId && clock.elapsedMillis >= before.elapsedMillis
        val elapsed = if (continuousClock) clock.elapsedMillis - before!!.elapsedMillis else 0
        // A clock correction reanchors only future buckets; it cannot alter elapsed duration.
        val expectedWall = before?.wall?.plusMillis(elapsed)
        val jumped = continuousClock && kotlin.math.abs(clock.wall.toEpochMilli() - expectedWall!!.toEpochMilli()) > 2_000
        val segments = if (old != null && continuousClock && elapsed > 0) {
            val scopes = listOf(Scope(old.packageName)) + old.features.map { Scope(old.packageName, it) }
            scopes.map { UsageSegment(it, before!!.wall, before.wall.plusMillis(elapsed)) }
        } else emptyList()
        val newApp = next?.takeIf { old?.packageName != it.packageName || !continuousClock }?.packageName
        if (next == null || old?.packageName != next.packageName || !continuousClock) {
            appStartedElapsed = next?.let { clock.elapsedMillis }
            featureStartedElapsed.clear()
        }
        featureStartedElapsed.keys.retainAll(next?.features.orEmpty())
        next?.features?.forEach { featureStartedElapsed.putIfAbsent(it, clock.elapsedMillis) }
        previous = clock
        surface = next
        return TrackingUpdate(segments, newApp, jumped)
    }

    fun sessionMillis(feature: Feature?, elapsedMillis: Long): Long {
        val start = if (feature == null) appStartedElapsed else featureStartedElapsed[feature]
        return start?.let { (elapsedMillis - it).coerceAtLeast(0) } ?: 0
    }

    /** Unobserved time after a process restart is never charged. */
    fun reset() {
        previous = null
        surface = null
        appStartedElapsed = null
        featureStartedElapsed.clear()
    }
}

data class HourBucket(val scope: Scope, val localDate: String, val hourStart: Instant, val durationMillis: Long)

object CalendarBuckets {
    fun split(segment: UsageSegment, zone: ZoneId): List<HourBucket> {
        require(!segment.end.isBefore(segment.start))
        val result = mutableListOf<HourBucket>()
        var cursor = segment.start
        while (cursor < segment.end) {
            val local = cursor.atZone(zone)
            val hour = local.truncatedTo(ChronoUnit.HOURS)
            val boundary = hour.plusHours(1).toInstant()
            val end = minOf(segment.end, boundary)
            result += HourBucket(segment.scope, local.toLocalDate().toString(), hour.toInstant(), end.toEpochMilli() - cursor.toEpochMilli())
            cursor = end
        }
        return result
    }
}
