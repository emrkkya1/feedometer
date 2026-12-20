package app.feedometer

import android.app.UiAutomation
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.accessibility.NodeReader
import app.feedometer.core.detection.YouTubeAdapter
import app.feedometer.core.enforcement.YouTubeCoverPlanner
import app.feedometer.core.model.Packages
import app.feedometer.core.detection.VisibleTree
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Explicitly invoked only with YouTube's public navigation visible.
 * No screenshot, raw accessibility text, account names or page content is exported. */
class PublicLayoutProbeTest {
    @Test fun supportedBrowserReadsOnlyTheExampleDomain() {
        val automation = InstrumentationRegistry.getInstrumentation().getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        automation.waitForIdle(500, 5_000)
        val root = requireNotNull(automation.rootInActiveWindow)
        @Suppress("DEPRECATION")
        try {
            assertTrue(app.feedometer.core.rules.Websites.browsers.containsKey(root.packageName?.toString()))
            assertEquals("example.com", NodeReader.browserHost(root))
        } finally { root.recycle() }
    }
    @Test fun youtubeNavigationHasMeasuredShortsTarget() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        automation.waitForIdle(500, 5_000)
        val root = requireNotNull(automation.rootInActiveWindow)
        val knownLabels = JSONArray()
        var visited = 0
        @Suppress("DEPRECATION")
        fun inspect(node: android.view.accessibility.AccessibilityNodeInfo, depth: Int) {
            if (++visited > 1200 || depth > 40) return
            val label = node.contentDescription?.toString()?.substringBefore(',')?.trim()
            if (label in setOf("Shorts", "Home", "Ana Sayfa", "Ana sayfa", "Subscriptions", "Abonelikler", "You", "Siz", "Library", "Kitaplık")) {
                val rect = android.graphics.Rect().also(node::getBoundsInScreen)
                val parent = node.parent
                knownLabels.put(JSONObject().put("knownNavigationLabel", label).put("id", node.viewIdResourceName ?: JSONObject.NULL)
                    .put("parentId", parent?.viewIdResourceName ?: JSONObject.NULL).put("class", node.className?.toString())
                    .put("clickable", node.isClickable).put("bounds", JSONArray(listOf(rect.left, rect.top, rect.right, rect.bottom))))
                parent?.recycle()
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                try { inspect(child, depth + 1) } finally { child.recycle() }
            }
        }
        inspect(root, 0)
        @Suppress("DEPRECATION")
        val snapshot = try { NodeReader.snapshot(root, 1) } finally { root.recycle() }
        assertEquals(Packages.YOUTUBE, snapshot.packageName)
        val detection = YouTubeAdapter().classify(snapshot)
        val covers = YouTubeCoverPlanner.plan(snapshot, detection, snapshot.viewport, true)
        val nodes = VisibleTree.read(snapshot).filter { it.id in setOf("shorts_tab", "home_tab", "subscriptions_tab", "account_tab", "pivot_bar_item") }
        val json = JSONObject().put("package", snapshot.packageName).put("screen", detection.screen.name)
            .put("navigation", JSONArray(nodes.map { node -> JSONObject().put("id", node.id).put("bounds", JSONArray(listOf(node.bounds.left, node.bounds.top, node.bounds.right, node.bounds.bottom))) }))
            .put("coverCount", covers.size)
            .put("knownNavigationControls", knownLabels)
            .put("structuralIds", JSONArray(VisibleTree.read(snapshot).mapNotNull { it.id }.distinct()))
        File(instrumentation.targetContext.cacheDir, "youtube-navigation-probe.json").writeText(json.toString(2))
        assertEquals("No corroborated Shorts navigation target; inspect text-free geometry", 1, covers.size)
    }
}
