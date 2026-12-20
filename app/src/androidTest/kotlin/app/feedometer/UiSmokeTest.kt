package app.feedometer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.Before
import org.junit.After

class UiSmokeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var screenLease: TestScreenLease
    @Before fun keepTestWindowAwake() { screenLease = TestScreenLease() }
    @After fun releaseTestWindow() { screenLease.close() }
    private fun text(id: Int) = compose.activity.getString(id)
    private val fixturePackage get() = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context.packageName

    @Test fun navigateAllTabsAndOpenDisclosure() {
        compose.onNodeWithText(text(R.string.home_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.insights)).performClick()
        compose.onNodeWithText(text(R.string.period_week)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.focus)).performClick()
        compose.onAllNodesWithText(text(R.string.focus_heading)).assertCountEquals(2)
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        if (!(compose.activity.application as FeedometerApplication).settings.state.value.disclosed) {
            compose.onNodeWithText(text(R.string.accessibility)).performClick()
            compose.onNodeWithText(text(R.string.disclosure_title)).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.cancel)).performClick()
        }
        compose.onNodeWithText(text(R.string.privacy)).assertExists()
    }

    @Test fun editorHasRealAppPickerAndValidation() {
        compose.onNodeWithContentDescription(text(R.string.new_rule)).performClick()
        compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
        compose.onAllNodesWithText(text(R.string.add_limit)).onLast().performClick()
        compose.onNodeWithText(text(R.string.choose_app)).performClick()
        compose.onNodeWithText(text(R.string.search_apps)).assertExists()
        compose.onNodeWithText(text(R.string.search_apps)).performTextInput(fixturePackage)
        compose.onNode(hasText(fixturePackage) and hasSetTextAction().not()).assertExists()
    }

    @Test fun editorSavesAnIndependentPersistentGroup() {
        val app = compose.activity.application as FeedometerApplication
        val title = "UI save test " + java.util.UUID.randomUUID()
        try {
            compose.waitUntil(5_000) { app.repository.apps.value.any { it.packageName == fixturePackage } }
            compose.onNodeWithContentDescription(text(R.string.new_rule)).performClick()
            compose.onNodeWithText(text(R.string.rule_name)).performTextInput(title)
            compose.onAllNodesWithText(text(R.string.add_limit)).onLast().performClick()
            compose.onNodeWithText(text(R.string.choose_app)).performClick()
            compose.onNodeWithText(text(R.string.search_apps)).performTextInput(fixturePackage)
            compose.onNode(hasText(fixturePackage) and hasSetTextAction().not()).performClick()
            compose.onNodeWithText(text(R.string.done)).performClick()
            compose.onNodeWithText(text(R.string.save)).performClick()
            compose.waitUntil(5_000) { app.repository.groups.value.any { it.group.title == title } }
            val stored = app.repository.groups.value.single { it.group.title == title }
            assertEquals(fixturePackage, stored.limits.single().domain().scope.packageName)
            assertEquals(1_800_000L, stored.limits.single().limit)
        } finally {
            runBlocking { app.repository.groups.value.filter { it.group.title == title }.forEach { app.repository.dao.deleteGroup(it.group.id) } }
        }
    }
}
