package app.feedometer.accessibility

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import app.feedometer.core.model.*

data class SourceEvidence(val directId: String? = null, val ancestorIds: Set<String> = emptySet())

/** All IPC happens on the service worker. Only structural, transient facts leave this class. */
object NodeReader {
    @Suppress("DEPRECATION")
    fun snapshot(root: AccessibilityNodeInfo, generation: Long): WindowSnapshot {
        val r = Rect().also(root::getBoundsInScreen)
        val viewport = Bounds(r.left, r.top, r.right, r.bottom)
        var visited = 0
        fun read(node: AccessibilityNodeInfo, depth: Int): UiNode {
            visited++
            val rect = Rect().also(node::getBoundsInScreen)
            val bounds = Bounds(rect.left, rect.top, rect.right, rect.bottom)
            val visible = node.isVisibleToUser && bounds.intersect(viewport) != null
            val children = mutableListOf<UiNode>()
            if (visible && depth < 32) {
                for (i in 0 until node.childCount) {
                    if (visited >= 800) break
                    val child = node.getChild(i) ?: continue
                    try { children += read(child, depth + 1) } finally { child.recycle() }
                }
            }
            return UiNode(node.viewIdResourceName, bounds, visible, node.isSelected, children)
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
