package app.feedometer.core

import app.feedometer.core.model.*
import app.feedometer.core.origin.*
import app.feedometer.core.rules.*
import app.feedometer.core.tracking.AppVisitItems
import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class GroupedLimitsTest {
    private val scope = Scope(Packages.INSTAGRAM, Feature.REEL_VIEWER)
    private fun evaluation(usage: Usage, dm: Boolean = false) = Evaluation(
        Detection(Packages.INSTAGRAM, Screen.REEL_VIEWER, setOf(Feature.REEL_VIEWER), windowId = 1, generation = 1), ZonedDateTime.parse("2026-12-19T12:00:00Z"),
        1_000, "boot", mapOf(scope to usage), reelAccess = ReelAccess.Permitted(if (dm) ReelOrigin.DM else ReelOrigin.REELS_TAB))

    @Test fun `session count permits nth item then blocks the next`() {
        val rule = Rule("count", scope, Mode.SESSION_ITEMS, 3)
        assertEquals(Decision.Allow, RuleEngine().evaluate(listOf(rule), evaluation(Usage(sessionItems = 3))))
        assertTrue(RuleEngine().evaluate(listOf(rule), evaluation(Usage(sessionItems = 4))) is Decision.Block)
    }
    @Test fun `DM items do not consume an exempt daily or session allowance`() {
        for (mode in listOf(Mode.DAILY_ITEMS, Mode.SESSION_ITEMS)) {
            val rule = Rule("count", scope, mode, 2, exemptDm = true)
            val usage = Usage(dailyItems = 10, sessionItems = 10, dailyDmItems = 8, sessionDmItems = 8)
            assertEquals(Decision.Allow, RuleEngine().evaluate(listOf(rule), evaluation(usage)))
            assertEquals(Decision.Allow, RuleEngine().evaluate(listOf(rule), evaluation(usage.copy(dailyItems = 20, sessionItems = 20), dm = true)))
            assertTrue(RuleEngine().evaluate(listOf(rule), evaluation(usage.copy(dailyItems = 11, sessionItems = 11))) is Decision.Block)
        }
    }
    @Test fun `DM exception cannot cancel another group or a whole app block`() {
        val exception = Rule("dm", scope, Mode.BLOCK, exemptDm = true)
        assertEquals(Decision.Allow, RuleEngine().evaluate(listOf(exception), evaluation(Usage(), true)))
        for (other in listOf(Rule("other", scope, Mode.BLOCK), Rule("app", Scope(Packages.INSTAGRAM), Mode.BLOCK))) {
            assertTrue(RuleEngine().evaluate(listOf(exception, other), evaluation(Usage(), true)) is Decision.Block)
        }
        assertTrue(RuleEngine().evaluate(listOf(exception), evaluation(Usage())) is Decision.Block)
    }
    @Test fun `pager advance loses DM exception`() {
        val rule = Rule("dm", scope, Mode.BLOCK, exemptDm = true)
        assertTrue(RuleEngine().evaluate(listOf(rule), evaluation(Usage(), true).copy(reelAccess = ReelAccess.Denied)) is Decision.Block)
    }
    @Test fun `visit persists within app and resets only on app change or explicit boundary`() {
        val visit = AppVisitItems()
        visit.enter(Packages.INSTAGRAM); visit.item(false); visit.item(true)
        visit.enter(Packages.INSTAGRAM)
        assertEquals(2L, visit.items); assertEquals(1L, visit.dmItems)
        visit.enter(Packages.YOUTUBE); assertEquals(0L, visit.items)
        visit.enter(Packages.INSTAGRAM); assertEquals(0L, visit.items)
        visit.item(false); visit.reset(); assertEquals(0L, visit.items)
    }
}
