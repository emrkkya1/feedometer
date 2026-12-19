package app.feedometer.core

import app.feedometer.core.model.*
import app.feedometer.core.rules.Scope
import app.feedometer.core.tracking.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class UsageTrackerTest {
    private val start = Instant.parse("2026-12-19T10:00:00Z")
    private val app = TrackedSurface(Packages.INSTAGRAM)
    private val reel = app.copy(features = setOf(Feature.REEL_VIEWER))
    private fun clock(elapsed: Long, wall: Instant = start.plusMillis(elapsed), boot: String = "boot") = ClockSample(elapsed, wall, boot)

    @Test fun `app foreground entry counted once`() {
        val t = UsageTracker()
        assertEquals(Packages.INSTAGRAM, t.update(app, clock(0)).openedPackage)
        assertNull(t.update(reel, clock(1000)).openedPackage)
        assertNull(t.update(reel, clock(2000)).openedPackage)
    }

    @Test fun `feature time and app time are independent deltas`() {
        val t = UsageTracker()
        t.update(app, clock(0))
        val first = t.update(reel, clock(10_000))
        assertEquals(1, first.segments.size)
        val next = t.update(app, clock(15_000))
        assertEquals(setOf(Scope(Packages.INSTAGRAM), Scope(Packages.INSTAGRAM, Feature.REEL_VIEWER)), next.segments.map { it.scope }.toSet())
        assertTrue(next.segments.all { it.durationMillis == 5000L })
    }

    @Test fun `screen off stops accounting until new foreground observation`() {
        val t = UsageTracker()
        t.update(app, clock(0))
        assertEquals(1000L, t.update(null, clock(1000)).segments.single().durationMillis)
        assertTrue(t.update(null, clock(100_000)).segments.isEmpty())
        assertTrue(t.update(app, clock(200_000)).segments.isEmpty())
    }

    @Test fun `wall clock forward cannot inflate duration`() {
        val t = UsageTracker()
        t.update(app, clock(0))
        val u = t.update(app, clock(1000, start.plusSeconds(86_400)))
        assertEquals(1000L, u.segments.single().durationMillis)
        assertTrue(u.clockDiscontinuity)
    }

    @Test fun `wall clock backward cannot erase duration`() {
        val t = UsageTracker()
        t.update(app, clock(0))
        val u = t.update(app, clock(1000, start.minusSeconds(3600)))
        assertEquals(1000L, u.segments.single().durationMillis)
        assertTrue(u.clockDiscontinuity)
    }

    @Test fun `reboot cannot charge unobserved time`() {
        val t = UsageTracker()
        t.update(app, clock(1000))
        assertTrue(t.update(app, clock(100_000, boot = "new")).segments.isEmpty())
    }

    @Test fun `elapsed rollback cannot make negative usage`() {
        val t = UsageTracker()
        t.update(app, clock(1000))
        assertTrue(t.update(app, clock(500)).segments.isEmpty())
    }

    @Test fun `process reset cannot restore running session`() {
        val t = UsageTracker()
        t.update(app, clock(0))
        t.reset()
        assertTrue(t.update(app, clock(999_000)).segments.isEmpty())
        assertEquals(0L, t.sessionMillis(null, 999_000))
    }

    @Test fun `application session survives feature changes but feature resets on departure`() {
        val t = UsageTracker()
        t.update(app, clock(0))
        t.update(reel, clock(1000))
        assertEquals(1500L, t.sessionMillis(null, 1500))
        assertEquals(500L, t.sessionMillis(Feature.REEL_VIEWER, 1500))
        t.update(app, clock(2000))
        assertEquals(0L, t.sessionMillis(Feature.REEL_VIEWER, 2500))
        assertEquals(2500L, t.sessionMillis(null, 2500))
    }

    @Test fun `midnight splits day and hour exactly`() {
        val scope = Scope(Packages.INSTAGRAM)
        val segment = UsageSegment(scope, Instant.parse("2026-12-19T20:59:50Z"), Instant.parse("2026-12-19T21:00:10Z"))
        val buckets = CalendarBuckets.split(segment, ZoneId.of("Europe/Istanbul"))
        assertEquals(listOf("2026-12-19", "2026-12-20"), buckets.map { it.localDate })
        assertEquals(listOf(10_000L, 10_000L), buckets.map { it.durationMillis })
    }

    @Test fun `all intervening hour boundaries are allocated`() {
        val s = UsageSegment(Scope(Packages.INSTAGRAM), start, start.plusSeconds(7 * 3600 + 30))
        val buckets = CalendarBuckets.split(s, ZoneId.of("UTC"))
        assertEquals(8, buckets.size)
        assertEquals(s.durationMillis, buckets.sumOf { it.durationMillis })
    }

    @Test fun `fall DST repeated hour has distinct instant keys`() {
        val s = UsageSegment(Scope(Packages.INSTAGRAM), Instant.parse("2026-10-25T00:30:00Z"), Instant.parse("2026-10-25T02:30:00Z"))
        val buckets = CalendarBuckets.split(s, ZoneId.of("Europe/Berlin"))
        assertEquals(3, buckets.size)
        assertEquals(3, buckets.map { it.hourStart }.distinct().size)
        assertEquals(7_200_000L, buckets.sumOf { it.durationMillis })
    }

    @Test fun `spring DST skipped hour does not invent usage`() {
        val s = UsageSegment(Scope(Packages.INSTAGRAM), Instant.parse("2026-03-29T00:30:00Z"), Instant.parse("2026-03-29T02:30:00Z"))
        assertEquals(7_200_000L, CalendarBuckets.split(s, ZoneId.of("Europe/Berlin")).sumOf { it.durationMillis })
    }

    @Test fun `fractional timezone buckets use local hour not UTC hour`() {
        val s = UsageSegment(Scope(Packages.INSTAGRAM), Instant.parse("2026-12-19T10:10:00Z"), Instant.parse("2026-12-19T10:20:00Z"))
        val b = CalendarBuckets.split(s, ZoneId.of("Asia/Kathmandu"))
        assertEquals(listOf(300_000L, 300_000L), b.map { it.durationMillis })
    }

    @Test fun `empty segment produces no bucket`() {
        assertTrue(CalendarBuckets.split(UsageSegment(Scope(Packages.INSTAGRAM), start, start), ZoneId.of("UTC")).isEmpty())
    }

    @Test fun `pager ignores repeated and comment indices`() {
        val counter = PagerCounter()
        assertEquals(1, counter.observe(1, 0, true, false))
        repeat(20) { assertEquals(0, counter.observe(1, 0, true, false)) }
        assertEquals(0, counter.observe(1, 5, true, true))
        assertEquals(1, counter.observe(1, 1, true, false))
        assertEquals(0, counter.observe(1, 2, false, false))
    }

    @Test fun `pager requires a usable item index`() {
        val counter = PagerCounter()
        assertEquals(0, counter.observe(1, null, true, false))
        assertEquals(0, counter.observe(1, -1, true, false))
        assertEquals(1, counter.observe(1, 4, true, false))
    }

    @Test fun `pager reset admits a fresh visit`() {
        val c = PagerCounter()
        c.observe(1, 0, true, false)
        c.reset()
        assertEquals(1, c.observe(1, 0, true, false))
    }
}
