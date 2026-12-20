package app.feedometer.core.enforcement

import app.feedometer.core.detection.VisibleTree
import app.feedometer.core.model.*

/** Only cover a measured Shorts tab in a corroborated bottom navigation row. */
object YouTubeCoverPlanner {
    fun plan(window: WindowSnapshot, detection: Detection, safe: Bounds, blocked: Boolean): List<PartialCover> {
        if (!blocked || window.packageName != Packages.YOUTUBE || window.generation != detection.generation || window.windowId != detection.windowId) return emptyList()
        val viewport = window.viewport.intersect(safe) ?: return emptyList()
        val nodes = VisibleTree.read(window)
        val target = nodes.singleOrNull { it.id == "shorts_tab" && it.bounds.top > viewport.top + viewport.height / 2 && it.bounds.intersect(viewport) == it.bounds } ?: return emptyList()
        val row = nodes.filter { it.id in setOf("home_tab", "shorts_tab", "subscriptions_tab", "library_tab", "account_tab", "pivot_bar_item") &&
            it.bounds.top < target.bounds.bottom && it.bounds.bottom > target.bounds.top && it.bounds.intersect(viewport) == it.bounds }
        if (row.map { it.bounds.left }.distinct().size < 3) return emptyList()
        return listOf(PartialCover(PartialCoverKind.SHORTS_BUTTON, target.bounds))
    }
}
