package app.feedometer

import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.core.rules.*
import app.feedometer.data.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Test

/** Invoked explicitly by the emulator scenario script, not as a normal connected test. */
class EnforcementSeedTest {
    @Test fun seedFixtureBlock() = runBlocking {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("seedFixture") == "true")
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FeedometerApplication
        app.repository.ready.await()
        app.settings.acceptDisclosure()
        val persistedSettings = app.settings.state.first { it.disclosed }
        val args = InstrumentationRegistry.getArguments()
        if (args.getString("qaAction") == "delete") app.repository.dao.deleteRule("qa-fixture-block")
        else {
            val mode = Mode.valueOf(args.getString("mode") ?: "BLOCK")
            val limit = args.getString("limit")?.toLong() ?: 0
            app.repository.dao.saveRule(RuleEntity.from(Rule("qa-fixture-block", Scope("app.feedometer.test"), mode, limit), "QA fixture boundary"))
        }
        if (args.getString("qaAction") == "pause") app.repository.dao.pause("qa-fixture-block", app.bootId(), android.os.SystemClock.elapsedRealtime() + 60_000)
        if (args.getString("qaAction") == "focus") {
            app.repository.dao.deleteRule("qa-fixture-block")
            app.settings.startFocus(setOf("app.feedometer.test"), 1, app.bootId())
        } else if (persistedSettings.focusPackages == setOf("app.feedometer.test")) app.settings.endFocus()
    }
}
