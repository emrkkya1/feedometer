package app.feedometer.core.detection

import app.feedometer.core.model.*

/** Candidate structural selectors, not a declaration of current-device compatibility. */
class InstagramAdapter : ScreenAdapter {
    override val packageName = Packages.INSTAGRAM

    override fun classify(window: WindowSnapshot): Detection {
        require(window.packageName == packageName)
        val nodes = VisibleTree.read(window)
        val ids = nodes.mapNotNull { it.id }.toSet()
        val selected = nodes.filter { it.selectedPath }.mapNotNull { it.id }.toSet()
        fun has(vararg candidates: String) = candidates.any { it in ids }

        // Stories must win over cached clips/tab content behind the viewer.
        val screen = when {
            has("reel_viewer_root", "reel_viewer_header", "reel_viewer_title") -> Screen.STORY_VIEWER
            has("layout_comment_thread", "comments_container") -> Screen.COMMENTS
            has("layout_comment_thread_edittext_multiline") && has("comment_composer_parent_updated") -> Screen.COMMENTS
            has("row_thread_composer_edittext", "direct_thread_messages_list") -> Screen.DM_CONVERSATION
            has("clips_viewer_view_pager", "clips_video_container") -> Screen.REEL_VIEWER
            has("direct_inbox", "inbox_refreshable_thread_list_recyclerview") -> Screen.DM_INBOX
            "clips_tab" in selected -> Screen.REELS_TAB
            "direct_tab" in selected -> Screen.DM_INBOX
            // Search input/recent/results win over a cached Explore tab/grid.
            nodes.any { it.id in setOf("search_edit_text", "action_bar_search_edit_text") && it.focused } -> Screen.SEARCH
            has("search_results_list", "search_results_recycler_view", "search_recent_list", "recent_searches_list") -> Screen.SEARCH
            "search_tab" in selected -> Screen.EXPLORE
            has("profile_header_container", "row_profile_header") || "profile_tab" in selected -> Screen.PROFILE
            has("profile_tab_layout") && has("profile_viewpager") &&
                has("profile_header_prominent_name", "row_profile_header_imageview_frame_layout") -> Screen.PROFILE
            "feed_tab" in selected || "feed_switcher" in selected -> Screen.HOME_FEED
            selected.none { it in setOf("clips_tab", "direct_tab", "search_tab", "profile_tab") } &&
                has("news_tab") && has("row_feed_profile_header") && has("feed_tab") && has("direct_tab") -> Screen.HOME_FEED
            else -> Screen.UNKNOWN
        }
        val features = when (screen) {
            Screen.STORY_VIEWER -> setOf(Feature.STORIES)
            Screen.COMMENTS -> setOf(Feature.COMMENTS)
            Screen.REEL_VIEWER -> buildSet {
                add(Feature.REEL_VIEWER)
                if ("clips_tab" in selected) add(Feature.REELS_TAB)
            }
            Screen.REELS_TAB -> setOf(Feature.REELS_TAB)
            Screen.DM_CONVERSATION, Screen.DM_INBOX -> setOf(Feature.DIRECT_MESSAGES)
            Screen.EXPLORE -> setOf(Feature.EXPLORE)
            Screen.SEARCH -> setOf(Feature.SEARCH)
            Screen.PROFILE -> setOf(Feature.PROFILE_POSTS)
            Screen.HOME_FEED -> setOf(Feature.HOME_FEED)
            else -> emptySet()
        }
        // Recommendation/feed-Reel regions require verified card ancestry. No generic
        // video_container or Follow-button heuristic is promoted to that capability.
        return Detection(packageName, screen, features, evidence = ids, windowId = window.windowId, generation = window.generation)
    }
}
