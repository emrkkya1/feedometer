package app.feedometer.accessibility

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import app.feedometer.core.model.*

data class SourceEvidence(val directId: String? = null, val ancestorIds: Set<String> = emptySet())

/** All IPC happens on the service worker. Only structural, transient facts leave this class. */
object NodeReader {
    /** Only a supported browser's visible, unfocused address field. Never page text.
     * Suppress while editing so a search query/typed draft cannot trigger blocking. */
    @Suppress("DEPRECATION")
    fun browserHost(root: AccessibilityNodeInfo): String? {
        val pkg = root.packageName?.toString() ?: return null
        val fields = app.feedometer.core.rules.Websites.browsers[pkg] ?: return null
        for (id in fields) {
            val nodes = root.findAccessibilityNodeInfosByViewId("$pkg:id/$id")
            try {
                for (node in nodes) if (node.isVisibleToUser && !node.isFocused) {
                    app.feedometer.core.rules.Websites.host(node.text?.toString().orEmpty())?.let { return it }
                }
            } finally { nodes.forEach { it.recycle() } }
        }
        return null
    }
    @Suppress("DEPRECATION")
    fun snapshot(root: AccessibilityNodeInfo, generation: Long): WindowSnapshot {
        val r = Rect().also(root::getBoundsInScreen)
        val viewport = Bounds(r.left, r.top, r.right, r.bottom)
        var visited = 0
        fun read(node: AccessibilityNodeInfo, depth: Int, youtubeNavigation: Boolean = false): UiNode {
            visited++
            val rect = Rect().also(node::getBoundsInScreen)
            val bounds = Bounds(rect.left, rect.top, rect.right, rect.bottom)
            val visible = node.isVisibleToUser && bounds.intersect(viewport) != null
            val resourceId = node.viewIdResourceName
            val inYoutubeNavigation = youtubeNavigation || (root.packageName?.toString() == Packages.YOUTUBE && resourceId == "${Packages.YOUTUBE}:id/pivot_bar")
            val children = mutableListOf<UiNode>()
            if (visible && depth < 32) {
                for (i in 0 until node.childCount) {
                    if (visited >= 800) break
                    val child = node.getChild(i) ?: continue
                    try { children += read(child, depth + 1, inYoutubeNavigation) } finally { child.recycle() }
                }
            }
            // YouTube reuses pivot_bar_item for every tab. Canonicalize only known
            // EN/TR navigation labels on that specific structural control; do not
            // retain arbitrary accessibility text or infer Shorts from page titles.
            val tab = if (root.packageName?.toString() == Packages.YOUTUBE &&
                (resourceId == "${Packages.YOUTUBE}:id/pivot_bar_item" ||
                    (inYoutubeNavigation && resourceId == null && node.isClickable && node.className?.toString() == "android.widget.Button"))) {
                when (node.contentDescription?.toString()?.substringBefore(',')?.trim()) {
                    "Shorts" -> "shorts_tab"
                    "Home", "Ana Sayfa", "Ana sayfa" -> "home_tab"
                    "Subscriptions", "Abonelikler" -> "subscriptions_tab"
                    "You", "Siz", "Library", "Kitaplık" -> "account_tab"
                    else -> null
                }
            } else null
            return UiNode(tab?.let { "${Packages.YOUTUBE}:id/$it" } ?: resourceId, bounds, visible, node.isSelected, children, focused = node.isFocused)
        }
        return WindowSnapshot(root.packageName.toString(), root.windowId, viewport, read(root, 0), generation)
    }

    @Suppress("DEPRECATION")
    fun sourceEvidence(source: AccessibilityNodeInfo?): SourceEvidence {
        val result = mutableSetOf<String>()
        var node = source
        var depth = 0
        var direct: String? = null
        while (node != null && depth++ < 8) {
            val current = node
            try {
                if (current.isVisibleToUser) current.viewIdResourceName?.let {
                    val id = it.substringAfter(":id/")
                    if (depth == 1) direct = id
                    result += id
                }
                node = current.parent
            } finally { current.recycle() }
        }
        node?.recycle()
        return SourceEvidence(direct, result)
    }
}
