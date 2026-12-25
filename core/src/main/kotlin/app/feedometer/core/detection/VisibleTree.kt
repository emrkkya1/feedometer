package app.feedometer.core.detection

import app.feedometer.core.model.Bounds
import app.feedometer.core.model.UiNode
import app.feedometer.core.model.WindowSnapshot

data class VisibleNode(val id: String?, val bounds: Bounds, val selectedPath: Boolean, val focused: Boolean = false)

/** Bounded independently of tree shape; descendants inherit clipping and selection. */
object VisibleTree {
    const val MAX_NODES = 1_200
    const val MAX_DEPTH = 36

    fun read(window: WindowSnapshot): List<VisibleNode> {
        val result = mutableListOf<VisibleNode>()
        var visited = 0
        fun visit(node: UiNode, clip: Bounds, depth: Int, selectedAncestor: Boolean) {
            if (visited >= MAX_NODES || depth > MAX_DEPTH) return
            visited++
            if (!node.visible) return
            val bounds = node.bounds.intersect(clip) ?: return
            val selected = selectedAncestor || node.selected
            // A selected tab icon may be a child rather than the tab container itself.
            val selectedChild = node.children.take(MAX_NODES).any { child ->
                child.visible && child.selected && child.bounds.intersect(bounds) != null
            }
            val resource = node.resourceId?.let { id ->
                when {
                    ":id/" !in id -> id
                    id.startsWith("${window.packageName}:id/") -> id.substringAfter(":id/")
                    else -> null
                }
            }
            result += VisibleNode(resource, bounds, selected || selectedChild, node.focused)
            for (child in node.children) {
                if (visited >= MAX_NODES) break
                visit(child, bounds, depth + 1, selected)
            }
        }
        visit(window.root, window.viewport, 0, false)
        return result
    }
}
