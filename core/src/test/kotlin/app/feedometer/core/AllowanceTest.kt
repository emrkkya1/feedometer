package app.feedometer.core

import app.feedometer.core.model.*
import app.feedometer.core.rules.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class AllowanceTest {
    private val pkg = Packages.INSTAGRAM
    private val allowance = Rule("time", Scope(pkg), Mode.DAILY_TIME, 1_800_000, entryId = "entry")
    private val feed = Rule("feed", Scope(pkg, Feature.HOME_FEED), Mode.BLOCK, entryId = "entry")
    private val nav = Rule("nav", Scope(pkg, Feature.REELS_TAB), Mode.BLOCK, entryId = "entry")
    private fun context(features: Set<Feature>, used: Long) = Evaluation(Detection(pkg, Screen.HOME_FEED, features, windowId = 1, generation = 1),
        ZonedDateTime.parse("2026-12-21T12:00:00Z"), 100, "boot", mapOf(Scope(pkg) to Usage(dailyMillis = used)))
    private val engine = RuleEngine()
    @Test fun allFeaturesRemainUsableUntilAllowanceExpires() {
        for (feature in listOf(Feature.HOME_FEED, Feature.REELS_TAB, Feature.REEL_VIEWER)) {
            assertEquals(Decision.Allow, engine.evaluate(listOf(allowance, feed, nav), context(setOf(feature), 1_799_999)))
        }
    }
    @Test fun onlySelectedFeaturesBlockAtBoundary() {
        assertEquals(Feature.HOME_FEED, (engine.evaluate(listOf(allowance, feed, nav), context(setOf(Feature.HOME_FEED), 1_800_000)) as Decision.Block).feature)
        assertEquals(Feature.REELS_TAB, (engine.evaluate(listOf(allowance, feed, nav), context(setOf(Feature.REELS_TAB), 1_800_000)) as Decision.Block).feature)
        assertEquals(Decision.Allow, engine.evaluate(listOf(allowance, feed, nav), context(setOf(Feature.DIRECT_MESSAGES), 1_800_000)))
    }
    @Test fun noAdvancedFeaturesRetainsWholeAppTimeLimit() {
        assertNull((engine.evaluate(listOf(allowance), context(emptySet(), 1_800_000)) as Decision.Block).feature)
    }
    @Test fun entriesAndExplicitBlocksStayIndependent() {
        val independent = feed.copy(id = "other", entryId = "other-entry")
        assertTrue(engine.evaluate(listOf(allowance, feed, independent), context(setOf(Feature.HOME_FEED), 0)) is Decision.Block)
        assertNull((engine.evaluate(listOf(allowance, feed, Rule("whole", Scope(pkg), Mode.BLOCK)), context(setOf(Feature.HOME_FEED), 0)) as Decision.Block).feature)
    }
    @Test fun pausedGateDoesNotAccidentallyActivateAdvancedRestrictions() {
        val ctx = context(setOf(Feature.HOME_FEED), 0).copy(pauses = listOf(RulePause("time", "boot", 1000), RulePause("feed", "boot", 1000)))
        assertEquals(Decision.Allow, engine.evaluate(listOf(allowance, feed), ctx))
    }
    @Test fun youtubeUsesSameAllowanceSemantics() {
        val gate = allowance.copy(scope = Scope(Packages.YOUTUBE))
        val shorts = feed.copy(scope = Scope(Packages.YOUTUBE, Feature.SHORTS_PLAYER))
        val ctx = context(emptySet(), 0).copy(detection = Detection(Packages.YOUTUBE, Screen.SHORTS_PLAYER, setOf(Feature.SHORTS_PLAYER), windowId = 1, generation = 1), usage = mapOf(Scope(Packages.YOUTUBE) to Usage(dailyMillis = 1_800_000)))
        assertEquals(Feature.SHORTS_PLAYER, (engine.evaluate(listOf(gate, shorts), ctx) as Decision.Block).feature)
        assertEquals(Decision.Allow, engine.evaluate(listOf(gate, shorts), ctx.copy(detection = ctx.detection.copy(features = emptySet(), screen = Screen.NORMAL_VIDEO))))
    }
}
