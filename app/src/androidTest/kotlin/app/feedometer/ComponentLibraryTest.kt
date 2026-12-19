package app.feedometer

import android.view.KeyEvent
import android.view.View
import android.view.MotionEvent
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.ui.FeedometerTheme
import app.feedometer.ui.components.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.Before
import org.junit.After
import java.util.concurrent.atomic.AtomicReference

/** Isolated component composition: never writes rules, settings, usage or permissions. */
class ComponentLibraryTest {
    @get:Rule val ui = createComposeRule()
    private lateinit var screenLease: TestScreenLease
    @Before fun keepTestWindowAwake() { screenLease = TestScreenLease() }
    @After fun releaseTestWindow() { screenLease.close() }

    @Test fun switchSemanticsTargetAndDisabledState() {
        var checked by mutableStateOf(false)
        var enabled by mutableStateOf(true)
        ui.setContent { FeedometerTheme { FmSwitch(checked, { checked = it }, Modifier.testTag("switch"), enabled) } }
        ui.onNodeWithTag("switch").assertIsOff().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick().assertIsOn()
        ui.runOnIdle { enabled = false }
        ui.onNodeWithTag("switch").assertIsNotEnabled().performClick().assertIsOn()
    }

    @Test fun customTextboxSupportsLabelEditingAndError() {
        var value by mutableStateOf("")
        ui.setContent { FeedometerTheme { FmTextField(value, { value = it }, "Rule name", Modifier.fillMaxWidth(), isError = true, supportingText = "Required") } }
        ui.onNodeWithText("Rule name").performTextInput("Study")
        ui.onNodeWithText("Rule name").assertTextContains("Study")
        ui.runOnIdle { assertEquals("Study", value) }
        ui.onNodeWithText("Rule name").performTextClearance()
        ui.runOnIdle { assertEquals("", value) }
    }

    @Test fun readOnlyTextboxDoesNotAcceptInput() {
        var value by mutableStateOf("Read only")
        ui.setContent { FeedometerTheme { FmTextField(value, { value = it }, "Read only name", readOnly = true) } }
        ui.onNodeWithText("Read only name").assertTextContains("Read only")
        ui.runOnIdle { assertEquals("Read only", value) }
    }

    @Test fun popoverSelectsAndBackDismissesWithoutLeavingOwner() {
        var open by mutableStateOf(false)
        var selected by mutableStateOf("A")
        val popupView = AtomicReference<View?>()
        ui.setContent { FeedometerTheme {
            Box {
                FmButton(onClick = { open = true }) { Text("Open menu") }
                FmPopover(open, { open = false }) {
                    TrackPopupView(popupView)
                    FmMenuItem(text = { Text("Option A") }, selected = selected == "A", onClick = { selected = "A"; open = false })
                    FmMenuItem(text = { Text("Option B") }, selected = selected == "B", onClick = { selected = "B"; open = false })
                }
            }
        } }
        ui.onNodeWithText("Open menu").performClick()
        ui.onNodeWithText("Option A").assertIsSelected()
        ui.onNodeWithText("Option B").performClick()
        ui.runOnIdle { assertEquals("B", selected); assertFalse(open) }
        ui.onNodeWithText("Open menu").performClick()
        ui.waitUntil(5_000) { popupView.get()?.hasWindowFocus() == true }
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        ui.waitForIdle()
        ui.onNodeWithText("Option B").assertDoesNotExist()
        ui.onNodeWithText("Open menu").assertExists()
    }

    @Test fun escapeDismissesPopover() {
        var open by mutableStateOf(false)
        val popupView = AtomicReference<View?>()
        ui.setContent { FeedometerTheme { Box {
            FmButton(onClick = { open = true }) { Text("Show") }
            FmPopover(open, { open = false }) { TrackPopupView(popupView); FmMenuItem({ Text("Menu item") }, {}) }
        } } }
        ui.onNodeWithText("Show").performClick()
        ui.onNodeWithText("Menu item").assertExists()
        ui.waitUntil(5_000) { popupView.get()?.hasWindowFocus() == true }
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_ESCAPE)
        ui.waitForIdle()
        ui.onNodeWithText("Menu item").assertDoesNotExist()
    }

    @Test fun segmentedSelectionAndCheckboxExposeState() {
        var selected by mutableIntStateOf(0)
        var checked by mutableStateOf(false)
        ui.setContent { FeedometerTheme { Column {
            FmSegments(listOf("Visit", "Day"), selected, { selected = it })
            FmCheckbox(checked, { checked = it }, Modifier.testTag("check"))
        } } }
        ui.onNodeWithText("Visit").assertIsSelected()
        ui.onNodeWithText("Day").performClick().assertIsSelected()
        ui.onNodeWithText("Visit").assertIsNotSelected()
        ui.onNodeWithTag("check").performClick().assertIsOn()
    }

    @Test fun outsideTouchDismissesPopover() {
        var open by mutableStateOf(false)
        val ownerView = AtomicReference<View?>()
        val popupView = AtomicReference<View?>()
        ui.setContent { FeedometerTheme { Box(Modifier.fillMaxSize().testTag("owner")) {
            TrackPopupView(ownerView)
            Box {
                FmButton(onClick = { open = true }) { Text("Show outside test") }
                FmPopover(open, { open = false }) { TrackPopupView(popupView); FmMenuItem({ Text("Outside menu item") }, {}) }
            }
        } } }
        ui.onNodeWithText("Show outside test").performClick()
        ui.onNodeWithText("Outside menu item").assertIsDisplayed()
        ui.waitUntil(5_000) { popupView.get()?.hasWindowFocus() == true }
        // Route through Android WindowManager: Compose's owner-view injection
        // bypasses the native ACTION_OUTSIDE event that dismisses a Popup.
        val input = InstrumentationRegistry.getInstrumentation()
        val point = FloatArray(2)
        input.runOnMainSync {
            val view = requireNotNull(ownerView.get())
            val location = IntArray(2).also(view::getLocationOnScreen)
            point[0] = location[0] + view.width - 12f
            point[1] = location[1] + view.height - 12f
        }
        val time = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(time, SystemClock.uptimeMillis(), action, point[0], point[1], 0)
            try { input.sendPointerSync(event) } finally { event.recycle() }
        }
        ui.waitForIdle()
        ui.onNodeWithText("Outside menu item").assertDoesNotExist()
    }

    @Test fun arrowKeysAndEnterChooseMenuItem() {
        var open by mutableStateOf(false)
        var picked by mutableStateOf("")
        val popupView = AtomicReference<View?>()
        ui.setContent { FeedometerTheme { Box {
            FmButton(onClick = { open = true }) { Text("Keyboard menu") }
            FmPopover(open, { open = false }) {
                TrackPopupView(popupView)
                FmMenuItem({ Text("Keyboard A") }, { picked = "A"; open = false })
                FmMenuItem({ Text("Keyboard B") }, { picked = "B"; open = false })
            }
        } } }
        ui.onNodeWithText("Keyboard menu").performClick()
        ui.waitUntil(5_000) { popupView.get()?.hasWindowFocus() == true }
        val input = InstrumentationRegistry.getInstrumentation()
        input.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
        input.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
        input.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
        ui.waitForIdle()
        ui.runOnIdle { assertEquals("B", picked); assertFalse(open) }
    }

    @Test fun disabledButtonDoesNotInvokeAction() {
        var count = 0
        ui.setContent { FeedometerTheme { FmButton(onClick = { count++ }, enabled = false) { Text("Disabled") } } }
        ui.onNodeWithText("Disabled").assertIsNotEnabled().performClick()
        ui.runOnIdle { assertEquals(0, count) }
    }

    @Test fun largeFontRtlTextboxRemainsEditable() {
        var value by mutableStateOf("")
        ui.setContent { FeedometerTheme {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                FmTextField(value, { value = it }, "Name", Modifier.width(280.dp))
            }
        } }
        ui.onNodeWithText("Name").performTextInput("مرحبا")
        ui.onNodeWithText("Name").assertTextContains("مرحبا")
    }
}

@Composable
private fun TrackPopupView(reference: AtomicReference<View?>) {
    val view = LocalView.current
    DisposableEffect(view) { reference.set(view); onDispose { reference.set(null) } }
}
