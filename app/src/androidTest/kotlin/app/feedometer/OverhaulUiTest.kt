package app.feedometer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.Before
import org.junit.After
import org.junit.runner.RunWith

/** Navigates unsaved drafts only. Never saves, toggles or deletes the owner's rules. */
@RunWith(AndroidJUnit4::class)
class OverhaulUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private lateinit var screenLease: TestScreenLease
    @Before fun keepTestWindowAwake() { screenLease = TestScreenLease() }
    @After fun releaseTestWindow() { screenLease.close() }
    private fun text(id: Int) = ui.activity.getString(id)

    @Test fun homeAndStatisticsHaveThreeTabNavigation() {
        ui.onNodeWithText(text(R.string.home_title)).assertExists()
        ui.onNodeWithText(text(R.string.insights)).performClick()
        ui.onNodeWithText(text(R.string.period_week)).assertExists()
        ui.onNodeWithText(text(R.string.period_month)).performClick()
        ui.onNodeWithText(text(R.string.recorded_time)).assertExists()
    }

    @Test fun unsavedGroupHasNameIconLimitsAndNestedPicker() {
        ui.onNodeWithContentDescription(text(R.string.new_rule)).performClick()
        ui.onNodeWithText(text(R.string.rule_name)).performTextInput("Unsaved UI check")
        ui.onNodeWithContentDescription(text(R.string.choose_icon)).performClick()
        ui.onNodeWithContentDescription("rocket").performClick()
        ui.onNodeWithText(text(R.string.limits)).assertExists()
        ui.onAllNodesWithText(text(R.string.add_limit)).onLast().performClick()
        ui.onNodeWithText(text(R.string.choose_app)).performClick()
        ui.onNodeWithText(text(R.string.search_apps)).assertExists()
        ui.onAllNodesWithContentDescription(text(R.string.close)).onLast().performClick()
        ui.onNodeWithText(text(R.string.advanced_settings)).assertIsNotEnabled()
    }
}
