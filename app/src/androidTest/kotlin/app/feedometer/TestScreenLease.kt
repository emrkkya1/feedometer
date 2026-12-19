package app.feedometer

import android.app.Activity
import android.view.WindowManager
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage

/** Temporary test-window flag only; never changes device timeout, lock or accessibility settings. */
internal class TestScreenLease {
    private val previous = mutableMapOf<Activity, Boolean>()
    init {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).forEach { activity ->
                previous[activity] = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
    fun close() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            previous.forEach { (activity, wasOn) -> if (!wasOn && !activity.isDestroyed) activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            previous.clear()
        }
    }
}
