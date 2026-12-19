package app.feedometer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.core.model.Packages
import app.feedometer.core.rules.Mode
import app.feedometer.data.*
import app.feedometer.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.Before
import org.junit.After

/** Controlled draft composition: no writes to the application's rule database. */
class LimitSettingsUiTest {
    @get:Rule val ui = createComposeRule()
    private lateinit var screenLease: TestScreenLease
    @Before fun keepTestWindowAwake() { screenLease = TestScreenLease() }
    @After fun releaseTestWindow() { screenLease.close() }
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(id: Int) = context.getString(id)
    private val apps = listOf(InstalledApp(Packages.INSTAGRAM, "Instagram"), InstalledApp("com.google.android.apps.maps", "Maps"))

    @Test fun exclusiveSwitchesAndWholeAppPrecedence() {
        var result: List<RuleEntity>? = null
        ui.setContent { FeedometerTheme { LimitEditor(apps, emptyList(), Packages.INSTAGRAM, "draft", {}, { result = it }) } }
        ui.onNodeWithText(text(R.string.advanced_settings)).performClick()
        ui.onNodeWithText(text(R.string.block_all_reels)).performClick().assertIsOn()
        ui.onNodeWithText(text(R.string.reels_count_limit)).performClick().assertIsOn()
        ui.onNodeWithText(text(R.string.block_all_reels)).assertIsOff()
        ui.onNodeWithText(text(R.string.allow_dm_reels)).performScrollTo().performClick().assertIsOn()
        ui.onNodeWithText(text(R.string.block_whole_app)).performScrollTo().performClick()
        ui.onNodeWithText(text(R.string.reels_count_limit)).assertIsNotEnabled()
        ui.onNodeWithText(text(R.string.block_feed)).assertIsNotEnabled()
        ui.onAllNodesWithText(text(R.string.done)).onLast().performScrollTo().performClick()
        ui.onNodeWithText(text(R.string.done)).performClick()
        ui.runOnIdle {
            val row = requireNotNull(result).single()
            assertNull(row.feature); assertEquals(Mode.BLOCK.name, row.mode); assertFalse(row.exemptDm)
        }
    }

    @Test fun sessionCountWithDmExceptionCompilesWithoutAnAppBlock() {
        var result: List<RuleEntity>? = null
        ui.setContent { FeedometerTheme { LimitEditor(apps, emptyList(), Packages.INSTAGRAM, "draft", {}, { result = it }) } }
        ui.onNodeWithText(text(R.string.daily_time)).performClick()
        ui.onNodeWithText(text(R.string.advanced_settings)).performClick()
        ui.onNodeWithText(text(R.string.reels_count_limit)).performClick()
        ui.onNodeWithText(text(R.string.allow_dm_reels)).performScrollTo().performClick()
        ui.onAllNodesWithText(text(R.string.done)).onLast().performScrollTo().performClick()
        ui.onNodeWithText(text(R.string.done)).performClick()
        ui.runOnIdle { val row = requireNotNull(result).single(); assertEquals(Mode.SESSION_ITEMS.name, row.mode); assertTrue(row.exemptDm); assertEquals(5L, row.limit) }
    }

    @Test fun otherAppsHaveNoAdvancedSettings() {
        ui.setContent { FeedometerTheme { LimitEditor(apps, emptyList(), "com.google.android.apps.maps", "draft", {}, {}) } }
        ui.onNodeWithText(text(R.string.advanced_settings)).assertIsNotEnabled()
    }
}
