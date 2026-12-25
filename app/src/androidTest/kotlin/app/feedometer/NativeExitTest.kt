package app.feedometer

import android.accessibilityservice.AccessibilityService
import android.app.UiAutomation
import android.content.ComponentName
import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.core.enforcement.ExitAction
import app.feedometer.core.enforcement.ExitController
import org.junit.Assert.*
import org.junit.Test

/** Real Android navigation against a disposable test Activity, not personal apps. */
class NativeExitTest {
    @Test fun backLeavesTheFixtureWithoutAFullScreenCover() = exercise(wholeApp = false)
    @Test fun homeLeavesTheFixtureWithoutAFullScreenCover() = exercise(wholeApp = true)
    private fun exercise(wholeApp: Boolean) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.packageName.endsWith(".qa"))
        val fixturePackage = instrumentation.context.packageName
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        context.startActivity(Intent().setComponent(ComponentName(fixturePackage, "app.feedometer.qa.FixtureActivity"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        automation.waitForIdle(500, 5000)
        fun foreground(): String? {
            val root = automation.rootInActiveWindow ?: return null
            @Suppress("DEPRECATION")
            return try { root.packageName?.toString() } finally { root.recycle() }
        }
        assertEquals(fixturePackage, foreground())
        val action = ExitController().next("fixture", wholeApp, 0)
        assertNotNull(action)
        val transition = automation.executeAndWaitForEvent({
            assertTrue(automation.performGlobalAction(if (action == ExitAction.HOME) AccessibilityService.GLOBAL_ACTION_HOME else AccessibilityService.GLOBAL_ACTION_BACK))
        }, { event -> event.eventType == android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.packageName?.toString()?.let { it != fixturePackage && it != "com.android.systemui" } == true }, 5000)
        @Suppress("DEPRECATION")
        transition.recycle()
        automation.waitForIdle(500, 5000)
        assertNotEquals(fixturePackage, foreground())
    }
}
