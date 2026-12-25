package app.feedometer.core.enforcement

import app.feedometer.core.detection.VisibleTree
import app.feedometer.core.model.*

enum class PartialCoverKind { HOME_FEED, REELS_BUTTON, SHORTS_BUTTON, EXPLORE_GRID }
data class PartialCover(val kind: PartialCoverKind, val bounds: Bounds)

/** Geometry only. Callers resolve policies separately; visible tab presence is not feature usage. */
object InstagramCoverPlanner {
    fun plan(window: WindowSnapshot, detection: Detection, safeDisplay: Bounds, blockFeed: Boolean, blockReelsButton: Boolean, blockExplore: Boolean = false): List<PartialCover> {
        if (window.packageName != Packages.INSTAGRAM || window.generation != detection.generation || window.windowId != detection.windowId) return emptyList()
        val viewport = window.viewport.intersect(safeDisplay) ?: return emptyList()
        val nodes = VisibleTree.read(window)
        val tabIds = setOf("feed_tab", "clips_tab", "direct_tab", "search_tab", "profile_tab")
        val tabs = nodes.filter { it.id in tabIds && it.bounds.intersect(viewport) == it.bounds && it.bounds.top > viewport.top + viewport.height / 2 }
        // Corroborate the navigation bar; a stray clips_tab somewhere in content is not enough.
        val reels = tabs.singleOrNull { it.id == "clips_tab" }
        val row = reels?.let { target -> tabs.filter { it.bounds.top < target.bounds.bottom && it.bounds.bottom > target.bounds.top } } ?: emptyList()
        if (row.map { it.id }.distinct().size < 3) return emptyList()
        val navTop = row.minOf { it.bounds.top }
        val result = mutableListOf<PartialCover>()
        if (blockExplore && detection.screen == Screen.EXPLORE) {
            val search = nodes.filter { it.id in setOf("search_edit_text", "action_bar_search_edit_text", "search_bar") &&
                it.bounds.top < viewport.top + viewport.height / 3 && !it.focused }.maxByOrNull { it.bounds.bottom }
            val gridCards = nodes.filter { it.id == "grid_card_layout_container" }
            val grid = nodes.filter { node -> (node.id in setOf("explore_grid", "explore_grid_recycler_view", "explore_popular_recycler_view", "explore_recycler_view", "explore_view_pager") ||
                // Current Instagram uses a generic recycler. Require an Explore
                // action bar AND multiple distinct measured grid-card children.
                (node.id == "recycler_view" && nodes.any { it.id == "explore_action_bar" } &&
                    gridCards.filter { it.bounds.intersect(node.bounds) == it.bounds }.map { it.bounds }.distinct().size >= 2)) &&
                node.bounds.width >= viewport.width * 3 / 4 && node.bounds.bottom > (search?.bounds?.bottom ?: navTop) }.maxByOrNull { it.bounds.height }
            if (search != null && grid != null) {
                val top = maxOf(search.bounds.bottom, grid.bounds.top)
                val bottom = minOf(navTop, grid.bounds.bottom)
                Bounds(viewport.left, top, viewport.right, bottom).takeUnless { it.isEmpty }?.let {
                    result += PartialCover(PartialCoverKind.EXPLORE_GRID, it)
                }
            }
        }
        if (blockFeed && detection.screen == Screen.HOME_FEED) {
            val headers = nodes.filter { it.id in setOf("title_logo", "action_bar_title_view", "action_bar_container", "news_tab", "action_bar_left_button") }
                .filter { it.bounds.top < viewport.top + viewport.height / 4 && it.bounds.bottom < viewport.top + viewport.height / 3 }
            val headerBottom = headers.maxOfOrNull { it.bounds.bottom }
            if (headerBottom != null) {
                val trayBottom = nodes.filter { it.id in setOf("reels_tray_container", "reel_tray_container", "tray_recycler_view", "reels_tray") }
                    .filter { it.bounds.top >= headerBottom && it.bounds.bottom < navTop && it.bounds.width > viewport.width / 2 }
                    .maxOfOrNull { it.bounds.bottom }
                // Current Instagram exposes an unnamed horizontal Stories row. Require
                // multiple distinct avatar cells above the first measured feed header,
                // with matching cell-bottom geometry, not arbitrary avatar presence.
                val firstPost = nodes.filter { it.id == "row_feed_profile_header" && it.bounds.top > headerBottom && it.bounds.top < navTop / 2 }
                    .minOfOrNull { it.bounds.top }
                val cells = if (firstPost != null) nodes.filter { it.id == "outer_container" && it.bounds.top >= headerBottom - 2 && it.bounds.bottom == firstPost }
                    .filter { cell -> nodes.any { avatar -> avatar.id == "avatar_image_view" && avatar.bounds.intersect(cell.bounds) == avatar.bounds &&
                        avatar.bounds.width >= viewport.width / 12 && avatar.bounds.width <= viewport.width / 3 &&
                        kotlin.math.abs(avatar.bounds.width - avatar.bounds.height) <= 2 } } else emptyList()
                val avatarTray = firstPost?.takeIf { cells.map { it.bounds.left }.distinct().size >= 2 }
                val top = maxOf(headerBottom, trayBottom ?: avatarTray ?: headerBottom)
                Bounds(viewport.left, top, viewport.right, navTop).takeUnless { it.isEmpty }?.let { result += PartialCover(PartialCoverKind.HOME_FEED, it) }
            }
        }
        if (blockReelsButton && reels != null) result += PartialCover(PartialCoverKind.REELS_BUTTON, reels.bounds)
        return result
    }
}
