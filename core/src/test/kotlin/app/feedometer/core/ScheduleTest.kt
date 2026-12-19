package app.feedometer.core

import app.feedometer.core.rules.Schedule
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

class ScheduleTest {
    private fun at(day: Int, hour: Int, minute: Int = 0) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, java.time.ZoneId.of("Europe/Istanbul"))

    @Test fun `ordinary schedule is start inclusive end exclusive`() {
        val schedule = Schedule(setOf(DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(17, 0))
        assertFalse(schedule.contains(at(21, 8, 59)))
        assertTrue(schedule.contains(at(21, 9)))
        assertTrue(schedule.contains(at(21, 16, 59)))
        assertFalse(schedule.contains(at(21, 17)))
        assertFalse(schedule.contains(at(22, 9)))
    }

    @Test fun `Friday overnight extends into Saturday not Sunday`() {
        val schedule = Schedule(setOf(DayOfWeek.FRIDAY), LocalTime.of(22, 0), LocalTime.of(6, 0))
        assertFalse(schedule.contains(at(18, 21, 59)))
        assertTrue(schedule.contains(at(18, 22)))
        assertTrue(schedule.contains(at(19, 5, 59)))
        assertFalse(schedule.contains(at(19, 6)))
        assertFalse(schedule.contains(at(20, 2)))
    }

    @Test fun `equal midnight endpoints cover selected calendar days`() {
        val schedule = Schedule(setOf(DayOfWeek.SATURDAY))
        assertTrue(schedule.contains(at(19, 0)))
        assertTrue(schedule.contains(at(19, 23, 59)))
        assertFalse(schedule.contains(at(20, 0)))
    }

    @Test fun `equal nonmidnight endpoints define full start day window`() {
        val schedule = Schedule(setOf(DayOfWeek.FRIDAY), LocalTime.NOON, LocalTime.NOON)
        assertFalse(schedule.contains(at(18, 11, 59)))
        assertTrue(schedule.contains(at(18, 12)))
        assertTrue(schedule.contains(at(19, 11, 59)))
        assertFalse(schedule.contains(at(19, 12)))
    }

    @Test fun `weekend schedule never leaks to weekdays`() {
        val schedule = Schedule(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY))
        for (day in 14..20) for (hour in 0..23) {
            assertEquals("day=$day hour=$hour", day in 19..20, schedule.contains(at(day, hour)))
        }
    }

    @Test fun `overnight minute coverage matches explicit owner day for full week`() {
        val schedule = Schedule(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), LocalTime.of(23, 30), LocalTime.of(2, 15))
        for (day in 14..20) for (minute in 0 until 1440) {
            val now = at(day, minute / 60, minute % 60)
            val expected = (minute >= 1410 && now.dayOfWeek in schedule.days) || (minute < 135 && now.minusDays(1).dayOfWeek in schedule.days)
            assertEquals(now.toString(), expected, schedule.contains(now))
        }
    }

    @Test(expected = IllegalArgumentException::class) fun `empty days rejected`() { Schedule(emptySet()) }
}
