package app.feedometer

import android.app.UiAutomation
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.accessibility.NodeReader
import app.feedometer.core.detection.*
import app.feedometer.core.enforcement.*
import app.feedometer.core.model.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Explicitly selected owner-visible public screens only; no arbitrary page text exported. */
class Release003PublicProbeTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun snapshot(): WindowSnapshot {
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        automation.waitForIdle(500, 5000)
        val root = requireNotNull(automation.rootInActiveWindow)
        @Suppress("DEPRECATION")
        return try { NodeReader.snapshot(root, 1) } finally { root.recycle() }
    }
    private fun record(name: String, w: WindowSnapshot, detection: Detection, covers: List<PartialCover>) {
        val data = JSONObject().put("package", w.packageName).put("screen", detection.screen.name)
            .put("structuralIds", JSONArray(VisibleTree.read(w).mapNotNull { it.id }.distinct()))
            .put("covers", JSONArray(covers.map { c -> JSONObject().put("kind", c.kind.name)
                .put("bounds", JSONArray(listOf(c.bounds.left, c.bounds.top, c.bounds.right, c.bounds.bottom))) }))
        File(instrumentation.targetContext.cacheDir, name).writeText(data.toString(2))
    }
    @Test fun exploreGridPreservesSearch() {
        val w = snapshot()
        assertEquals(Packages.INSTAGRAM, w.packageName)
        val d = InstagramAdapter().classify(w)
        val covers = InstagramCoverPlanner.plan(w, d, w.viewport, false, false, true)
        record("explore-probe.json", w, d, covers)
        assertEquals(Screen.EXPLORE, d.screen)
        assertEquals(1, covers.count { it.kind == PartialCoverKind.EXPLORE_GRID })
    }
    @Test fun searchHasNoExploreCover() {
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val root = requireNotNull(automation.rootInActiveWindow)
        @Suppress("DEPRECATION")
        try {
            assertEquals(Packages.INSTAGRAM, root.packageName?.toString())
            val fields = root.findAccessibilityNodeInfosByViewId("${Packages.INSTAGRAM}:id/action_bar_search_edit_text")
            try { assertTrue(fields.any { it.isVisibleToUser && it.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK) }) }
            finally { fields.forEach { it.recycle() } }
        } finally { root.recycle() }
        automation.waitForIdle(500, 5000)
        val w = snapshot()
        assertEquals(Packages.INSTAGRAM, w.packageName)
        val d = InstagramAdapter().classify(w)
        val covers = InstagramCoverPlanner.plan(w, d, w.viewport, false, false, true)
        record("search-probe.json", w, d, covers)
        assertEquals(Screen.SEARCH, d.screen)
        assertTrue(covers.isEmpty())
    }
    @Test fun youtubeNavigationGraySample() {
        val w = snapshot()
        assertEquals(Packages.YOUTUBE, w.packageName)
        val cover = YouTubeCoverPlanner.plan(w, YouTubeAdapter().classify(w), w.viewport, true).single()
        val bitmap = requireNotNull(instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).takeScreenshot())
        try {
            // Background-only strip in the neighboring unblocked Home tab. Never
            // save a screenshot or inspect text/content pixels above navigation.
            val bounds = cover.bounds
            val histogram = mutableMapOf<Int, Int>()
            check(bounds.left > 24) { "No measured neighboring navigation strip" }
            for (y in listOf(bounds.top + 3, bounds.top + bounds.height / 4, bounds.top + bounds.height / 2, bounds.bottom - 8)) {
                // Far left of the Home control avoids its centered icon/label.
                for (x in 8 until minOf(40, bounds.left - 8, bitmap.width) step 2) {
                    val pixel = bitmap.getPixel(x, y.coerceIn(0, bitmap.height - 1))
                    histogram[pixel] = (histogram[pixel] ?: 0) + 1
                }
            }
            val color = requireNotNull(histogram.maxByOrNull { it.value }).key
            File(instrumentation.targetContext.cacheDir, "youtube-navigation-color.txt").writeText("#%06X".format(color and 0xffffff))
        } finally { bitmap.recycle() }
    }
}
