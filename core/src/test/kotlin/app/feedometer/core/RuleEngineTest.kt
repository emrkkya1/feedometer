package app.feedometer.core

import app.feedometer.core.model.*
import app.feedometer.core.origin.ReelAccess
import app.feedometer.core.origin.ReelOrigin
import app.feedometer.core.rules.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class RuleEngineTest {
    private val app = Scope(Packages.INSTAGRAM)
    private val reels = Scope(Packages.INSTAGRAM, Feature.REEL_VIEWER)
    private val now = ZonedDateTime.parse("2026-12-19T14:00:00+03:00[Europe/Istanbul]")
    private val engine = RuleEngine()
    private fun context(
        usage: Map<Scope, Usage> = emptyMap(),
        access: ReelAccess = ReelAccess.Unverified,
        features: Set<Feature> = setOf(Feature.REEL_VIEWER),
    ) = Evaluation(
        Detection(Packages.INSTAGRAM, Screen.REEL_VIEWER, features, windowId = 1, generation = 1),
        now, 10_000, "boot", usage, reelAccess = access,
    )

    @Test fun `no rules allows`() = assertEquals(Decision.Allow, engine.evaluate(emptyList(), context()))

    @Test fun `unlimited reel never cancels application daily limit`() {
        val result = engine.evaluate(listOf(Rule("app", app, Mode.DAILY_TIME, 45 * 60_000), Rule("reels", reels, Mode.UNLIMITED)), context(mapOf(app to Usage(dailyMillis = 45 * 60_000))))
        assertEquals(Decision.Block(Reason.DAILY_TIME, setOf("app"), null), result)
    }

    @Test fun `DM exception never cancels app block`() {
        assertEquals(Decision.Block(Reason.COMPLETE_BLOCK, setOf("app"), null), engine.evaluate(listOf(Rule("app", app, Mode.BLOCK), Rule("dm", reels, Mode.DM_ONLY)), context(access = ReelAccess.Permitted(ReelOrigin.DM))))
    }

    @Test fun `feature budget does not use whole application duration`() {
        val rules = listOf(Rule("app", app, Mode.DAILY_TIME, 2_700_000), Rule("reels", reels, Mode.DAILY_TIME, 300_000))
        val usage = mapOf(app to Usage(dailyMillis = 600_000), reels to Usage(dailyMillis = 100_000))
        assertEquals(Decision.Allow, engine.evaluate(rules, context(usage)))
    }

    @Test fun `reel limit leaves DMs usable`() {
        assertEquals(Decision.Allow, engine.evaluate(listOf(Rule("reels", reels, Mode.BLOCK)), context(features = setOf(Feature.DIRECT_MESSAGES))))
    }

    @Test fun `hourly limit includes exact boundary`() {
        val rule = Rule("hour", app, Mode.HOURLY_TIME, 100)
        assertEquals(Decision.Allow, engine.evaluate(listOf(rule), context(mapOf(app to Usage(hourlyMillis = 99)))))
        assertEquals(Reason.HOURLY_TIME, (engine.evaluate(listOf(rule), context(mapOf(app to Usage(hourlyMillis = 100)))) as Decision.Block).reason)
    }

    @Test fun `session limit includes boundary`() {
        val result = engine.evaluate(listOf(Rule("session", app, Mode.SESSION_TIME, 100)), context(mapOf(app to Usage(sessionMillis = 100))))
        assertEquals(Reason.SESSION_TIME, (result as Decision.Block).reason)
    }

    @Test fun `zero time budget blocks immediately`() {
        assertTrue(engine.evaluate(listOf(Rule("zero", reels, Mode.DAILY_TIME, 0)), context()) is Decision.Block)
    }

    @Test fun `Nth opening allowed but N plus one blocked`() {
        val rule = Rule("opens", app, Mode.DAILY_OPENS, 3)
        assertEquals(Decision.Allow, engine.evaluate(listOf(rule), context(mapOf(app to Usage(dailyOpens = 3)))))
        assertEquals(Reason.OPEN_COUNT, (engine.evaluate(listOf(rule), context(mapOf(app to Usage(dailyOpens = 4)))) as Decision.Block).reason)
    }

    @Test fun `item quota admits current last item`() {
        val rule = Rule("items", reels, Mode.DAILY_ITEMS, 5)
        assertEquals(Decision.Allow, engine.evaluate(listOf(rule), context(mapOf(reels to Usage(dailyItems = 5)))))
        assertTrue(engine.evaluate(listOf(rule), context(mapOf(reels to Usage(dailyItems = 6)))) is Decision.Block)
    }

    @Test fun `DM only rejects every other explicit origin`() {
        for (origin in ReelOrigin.entries.filterNot { it == ReelOrigin.DM }) {
            assertTrue(origin.name, engine.evaluate(listOf(Rule("dm", reels, Mode.DM_ONLY)), context(access = ReelAccess.Permitted(origin))) is Decision.Block)
        }
        assertEquals(Decision.Allow, engine.evaluate(listOf(Rule("dm", reels, Mode.DM_ONLY)), context(access = ReelAccess.Permitted(ReelOrigin.DM))))
    }

    @Test fun `single reel rejects unverified or denied session`() {
        val rule = Rule("single", reels, Mode.SINGLE_REEL)
        assertTrue(engine.evaluate(listOf(rule), context()) is Decision.Block)
        assertEquals(Reason.NEXT_REEL, (engine.evaluate(listOf(rule), context(access = ReelAccess.Denied)) as Decision.Block).reason)
        assertEquals(Decision.Allow, engine.evaluate(listOf(rule), context(access = ReelAccess.Permitted(ReelOrigin.PROFILE))))
    }

    @Test fun `pause affects only named rule`() {
        val result = engine.evaluate(listOf(Rule("app", app, Mode.BLOCK), Rule("reels", reels, Mode.BLOCK)), context().copy(pauses = listOf(RulePause("reels", "boot", 11_000))))
        assertEquals(Decision.Block(Reason.COMPLETE_BLOCK, setOf("app"), null), result)
    }

    @Test fun `pause expires at exact end`() {
        val rule = Rule("app", app, Mode.BLOCK)
        assertEquals(Decision.Allow, engine.evaluate(listOf(rule), context().copy(pauses = listOf(RulePause("app", "boot", 10_001)))))
        assertTrue(engine.evaluate(listOf(rule), context().copy(pauses = listOf(RulePause("app", "boot", 10_000)))) is Decision.Block)
    }

    @Test fun `pause from different boot cannot exempt rule`() {
        assertTrue(engine.evaluate(listOf(Rule("app", app, Mode.BLOCK)), context().copy(pauses = listOf(RulePause("app", "old", 1_000_000)))) is Decision.Block)
    }

    @Test fun `focus overrides pauses and unlimited rules`() {
        val result = engine.evaluate(listOf(Rule("app", app, Mode.UNLIMITED)), context().copy(focus = FocusSession(setOf(Packages.INSTAGRAM), "boot", 20_000)))
        assertEquals(Decision.Block(Reason.FOCUS, emptySet(), null), result)
    }

    @Test fun `focus from old boot or expired focus is not restored`() {
        for (focus in listOf(FocusSession(setOf(Packages.INSTAGRAM), "old", 20_000), FocusSession(setOf(Packages.INSTAGRAM), "boot", 10_000))) {
            assertEquals(Decision.Allow, engine.evaluate(emptyList(), context().copy(focus = focus)))
        }
    }

    @Test fun `disabled rules and other packages ignored`() {
        val rules = listOf(Rule("disabled", app, Mode.BLOCK, enabled = false), Rule("youtube", Scope(Packages.YOUTUBE), Mode.BLOCK))
        assertEquals(Decision.Allow, engine.evaluate(rules, context()))
    }

    @Test fun `unknown screen still enforces application cap`() {
        val c = context().let { it.copy(detection = it.detection.copy(screen = Screen.UNKNOWN, features = emptySet())) }
        assertTrue(engine.evaluate(listOf(Rule("app", app, Mode.BLOCK)), c) is Decision.Block)
    }

    @Test fun `rule list ordering does not change blocking outcome`() {
        val rules = listOf(Rule("b", reels, Mode.BLOCK), Rule("a", app, Mode.DAILY_TIME, 1))
        val c = context(mapOf(app to Usage(dailyMillis = 1)))
        assertEquals(engine.evaluate(rules, c), engine.evaluate(rules.reversed(), c))
        assertEquals(setOf("a", "b"), (engine.evaluate(rules, c) as Decision.Block).ruleIds)
    }

    @Test fun `strong block wins over delay`() {
        assertTrue(engine.evaluate(listOf(Rule("delay", app, Mode.OPEN_DELAY, 10_000), Rule("block", app, Mode.BLOCK)), context().copy(openingElapsedMillis = 9_000)) is Decision.Block)
    }

    @Test fun `longest opening delay wins and ends once`() {
        val rules = listOf(Rule("short", app, Mode.OPEN_DELAY, 2_000), Rule("long", app, Mode.OPEN_DELAY, 5_000))
        assertEquals(Decision.Wait(4_000, setOf("short", "long")), engine.evaluate(rules, context().copy(openingElapsedMillis = 9_000)))
        assertEquals(Decision.Allow, engine.evaluate(rules, context().copy(openingElapsedMillis = 5_000)))
    }

    @Test(expected = IllegalArgumentException::class) fun `negative budgets rejected`() { Rule("bad", app, Mode.DAILY_TIME, -1) }
    @Test(expected = IllegalArgumentException::class) fun `DM mode cannot cover entire app`() { Rule("bad", app, Mode.DM_ONLY) }
    @Test(expected = IllegalArgumentException::class) fun `negative usage rejected`() { Usage(dailyMillis = -1) }
}
