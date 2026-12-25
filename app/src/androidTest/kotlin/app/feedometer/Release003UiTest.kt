package app.feedometer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.core.model.*
import app.feedometer.core.rules.*
import app.feedometer.core.strict.*
import app.feedometer.data.*
import app.feedometer.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.Before
import org.junit.After
import org.junit.Assert.*

class Release003UiTest {
    @get:Rule val ui = createComposeRule()
    private lateinit var lease: TestScreenLease
    @Before fun awake() { lease = TestScreenLease() }
    @After fun finish() { lease.close() }
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(id: Int) = context.getString(id)
    @Test fun exploreEditorPreservesAllowanceWithoutBlockingSearch() {
        var result: List<RuleEntity>? = null
        val apps = listOf(InstalledApp(Packages.INSTAGRAM, "Instagram"))
        ui.setContent { FeedometerTheme { LimitEditor(apps, emptyList(), Packages.INSTAGRAM, "draft", {}, { result = it }) } }
        ui.onNodeWithText(text(R.string.advanced_settings)).performClick()
        ui.onNodeWithText(text(R.string.block_explore)).performClick().assertIsOn()
        ui.onAllNodesWithText(text(R.string.done)).onLast().performScrollTo().performClick()
        ui.onNodeWithText(text(R.string.done)).performClick()
        ui.runOnIdle {
            val rows = requireNotNull(result)
            assertEquals(2, rows.size)
            assertTrue(rows.any { it.feature == Feature.EXPLORE.name })
            assertFalse(rows.any { it.feature == Feature.SEARCH.name })
            assertEquals(1_800_000L, rows.single { it.feature == null }.limit)
        }
    }
    @Test fun strictActivationRequiresSecondConfirmationAndDoesNotActivateOnOpen() {
        var activations = 0
        ui.setContent { FeedometerTheme { StrictModeScreen(StrictState(loaded = true), 0, "boot", false, true,
            {}, { _, _, _, _, _, _ -> activations++ }, {}, { _, _ -> }) } }
        ui.runOnIdle { assertEquals(0, activations) }
        ui.onNodeWithText(text(R.string.strict_activate)).performScrollTo().performClick()
        ui.onNodeWithText(text(R.string.strict_confirm_title)).assertExists()
        ui.runOnIdle { assertEquals(0, activations) }
        ui.onAllNodesWithText(text(R.string.strict_activate)).onLast().performClick()
        ui.runOnIdle { assertEquals(1, activations) }
    }
    @Test fun activeStrictModeShowsRecoveryAndDoesNotAllowEarlyEmergencyUnlock() {
        var unlocked = false
        val state = StrictState(loaded = true, enabled = true, duration = StrictDuration.UNTIL_UNLOCKED,
            unlock = StrictUnlock.COOLDOWN, emergency = StrictCountdown(60_000, "boot", 0))
        ui.setContent { FeedometerTheme { StrictModeScreen(state, 1000, "boot", false, true,
            {}, { _, _, _, _, _, _ -> }, {}, { _, _ -> unlocked = true }) } }
        ui.onNodeWithText(text(R.string.strict_finish_emergency)).performScrollTo().assertIsNotEnabled()
        ui.runOnIdle { assertFalse(unlocked) }
    }
}
