package app.feedometer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.core.model.*
import app.feedometer.core.rules.*
import app.feedometer.data.*
import app.feedometer.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.Before
import org.junit.After
import org.junit.Assert.*

/** Draft-only screens: these tests do not modify personal rules or install updates. */
class Release002UiTest {
    @get:Rule val ui = createComposeRule()
    private lateinit var lease: TestScreenLease
    @Before fun awake() { lease = TestScreenLease() }
    @After fun finish() { lease.close() }
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(id: Int) = context.getString(id)
    private val apps = listOf(InstalledApp(Packages.YOUTUBE, "YouTube"), InstalledApp(Packages.INSTAGRAM, "Instagram"))

    @Test fun youtubeAdvancedChoicesRetainAllowanceAndFeatureScopes() {
        var result: List<RuleEntity>? = null
        ui.setContent { FeedometerTheme { LimitEditor(apps, emptyList(), Packages.YOUTUBE, "draft", {}, { result = it }) } }
        ui.onNodeWithText(text(R.string.advanced_settings)).assertIsEnabled().performClick()
        ui.onNodeWithText(text(R.string.block_shorts)).performClick().assertIsOn()
        ui.onNodeWithText(text(R.string.block_shorts_nav)).performClick().assertIsOn()
        ui.onAllNodesWithText(text(R.string.done)).onLast().performScrollTo().performClick()
        ui.onNodeWithText(text(R.string.allowance_hint)).assertExists()
        ui.onNodeWithText(text(R.string.done)).performClick()
        ui.runOnIdle {
            val rows = requireNotNull(result)
            assertEquals(3, rows.size)
            assertTrue(rows.any { it.feature == null && it.mode == Mode.DAILY_TIME.name && it.limit == 1_800_000L })
            assertEquals(setOf(Feature.SHORTS_TAB.name, Feature.SHORTS_PLAYER.name), rows.mapNotNull { it.feature }.toSet())
            assertEquals(1, rows.map { it.entryId }.distinct().size)
        }
    }
    @Test fun websiteSuggestionSavesOnlyNormalizedDomain() {
        var result: List<RuleEntity>? = null
        ui.setContent { FeedometerTheme { WebsiteEditor(apps, null, "draft", {}, { result = it }) } }
        ui.onNodeWithText("youtube.com").performScrollTo().performClick()
        ui.onNodeWithText(text(R.string.done)).performClick()
        ui.runOnIdle { assertEquals("web:youtube.com", requireNotNull(result).single().packageName) }
    }
    @Test fun settingsToggleAndManualCheckAreIndependent() {
        var automatic by mutableStateOf(true)
        var checked = 0
        ui.setContent { FeedometerTheme { SettingsScreen(Modifier.fillMaxSize(), {}, {}, automatic, { automatic = it }, checkUpdates = { checked++ }) } }
        ui.onNodeWithContentDescription(text(R.string.automatic_updates)).performScrollTo().performClick().assertIsOff()
        ui.onNodeWithText(text(R.string.check_updates)).performScrollTo().performClick()
        ui.runOnIdle { assertEquals(1, checked); assertFalse(automatic) }
        ui.onNodeWithText(text(R.string.open_source_notices)).performScrollTo().assertExists()
    }
}
