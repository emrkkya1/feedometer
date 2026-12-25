package app.feedometer.core

import app.feedometer.core.strict.*
import org.junit.Assert.*
import org.junit.Test

class StrictModeTest {
    private val timer = StrictCountdown(60_000, "boot", 1000)
    private fun state(duration: StrictDuration = StrictDuration.TIMED, unlock: StrictUnlock = StrictUnlock.NONE) =
        StrictState(loaded = true, enabled = true, duration = duration, unlock = unlock, timer = timer)
    @Test fun timedAutomaticExpiresAtBoundary() {
        assertTrue(state().locked(60_999, "boot", false))
        assertFalse(state().locked(61_000, "boot", false))
    }
    @Test fun pinAndChargerStillRequireUnlockAfterTimer() {
        for (method in listOf(StrictUnlock.PIN, StrictUnlock.CHARGER, StrictUnlock.COOLDOWN)) {
            assertTrue(state(unlock = method).locked(100_000, "boot", false))
            assertTrue(state(unlock = method).durationReady(100_000, "boot", false))
            assertFalse(state(unlock = method).durationReady(1000, "boot", false))
        }
    }
    @Test fun noExpiryNeverAutomaticallyUnlocks() {
        assertTrue(state(StrictDuration.UNTIL_UNLOCKED, StrictUnlock.COOLDOWN).locked(Long.MAX_VALUE, "boot", false))
        assertTrue(state(StrictDuration.UNTIL_UNLOCKED, StrictUnlock.PIN).durationReady(0, "boot", false))
    }
    @Test fun schedulesAndCombinedUnlockConditions() {
        assertTrue(state(StrictDuration.SCHEDULES).locked(0, "boot", true))
        assertFalse(state(StrictDuration.SCHEDULES).locked(0, "boot", false))
        assertTrue(state(StrictDuration.SCHEDULES, StrictUnlock.PIN).locked(0, "boot", false))
        assertFalse(state(StrictDuration.SCHEDULES, StrictUnlock.PIN).durationReady(0, "boot", true))
    }
    @Test fun independentActionLocks() {
        val s = state().copy(actions = setOf(LockedAction.EDIT_RULES))
        assertTrue(s.blocks(LockedAction.EDIT_RULES, 1000, "boot", false))
        assertFalse(s.blocks(LockedAction.TOGGLE_PAUSE, 1000, "boot", false))
        assertFalse(s.copy(enabled = false).blocks(LockedAction.EDIT_RULES, 1000, "boot", false))
        assertTrue(StrictState().blocks(LockedAction.EDIT_RULES, 0, "boot", false))
    }
    @Test fun rebootResumesCheckpointWithoutWallClockBypass() {
        val saved = timer.checkpoint(31_000, "boot")
        assertEquals(30_000, saved.remaining)
        assertEquals(30_000, saved.left(999_999, "new-boot"))
        val resumed = saved.checkpoint(2000, "new-boot")
        assertEquals(29_000, resumed.left(3000, "new-boot"))
    }
    @Test fun backwardsElapsedCannotExtendPastSavedRemainingOrShortenWait() {
        assertEquals(60_000, timer.left(0, "boot"))
        assertEquals(0, timer.left(100_000, "boot"))
    }
    @Test fun emergencyWaitSurvivesReboot() {
        val recovery = StrictCountdown(60_000, "boot", 1000).checkpoint(21_000, "boot")
        assertEquals(40_000, recovery.left(50, "reboot"))
        assertEquals(0, recovery.checkpoint(50, "reboot").left(40_050, "reboot"))
    }
}
