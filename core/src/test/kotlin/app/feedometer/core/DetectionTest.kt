package app.feedometer.core

import app.feedometer.core.detection.*
import app.feedometer.core.model.*
import org.junit.Assert.*
import org.junit.Test

/** Independently authored synthetic regressions; these are not captured device fixtures. */
class DetectionTest {
    private val viewport = Bounds(0, 0, 1080, 2200)
    private fun node(id: String? = null, bounds: Bounds = viewport, visible: Boolean = true, selected: Boolean = false, children: List<UiNode> = emptyList()) = UiNode(id, bounds, visible, selected, children)
    private fun snapshot(vararg children: UiNode, pkg: String = Packages.INSTAGRAM) = WindowSnapshot(pkg, 4, viewport, node(children = children.toList()), 12)
    private fun instagram(vararg children: UiNode) = InstagramAdapter().classify(snapshot(*children))

    @Test fun `story with hidden cached clips remains story`() {
        val d = instagram(node("reel_viewer_root"), node("clips_viewer_view_pager", Bounds(1080, 0, 1080, 2200)))
        assertEquals(Screen.STORY_VIEWER, d.screen)
        assertEquals(setOf(Feature.STORIES), d.features)
    }

    @Test fun `fully offscreen clips never means Reel viewer`() {
        assertEquals(Screen.UNKNOWN, instagram(node("clips_video_container", Bounds(1200, 0, 2280, 2200))).screen)
    }

    @Test fun `invisible parent hides visible child`() {
        assertEquals(Screen.UNKNOWN, instagram(node(visible = false, children = listOf(node("clips_viewer_view_pager")))).screen)
    }

    @Test fun `selected tab icon child identifies tab`() {
        assertEquals(Screen.REELS_TAB, instagram(node("clips_tab", children = listOf(node("tab_icon", selected = true)))).screen)
    }

    @Test fun `unselected Reels tab does not block normal feed`() {
        assertEquals(Screen.HOME_FEED, instagram(node("clips_tab"), node("feed_tab", selected = true)).screen)
    }
    @Test fun `current Home markers classify feed even when tab loses selected flag`() {
        val markers = arrayOf(node("news_tab"), node("row_feed_profile_header"), node("feed_tab"), node("direct_tab"))
        assertEquals(Screen.HOME_FEED, instagram(*markers).screen)
        assertEquals(Screen.EXPLORE, instagram(*markers, node("search_tab", selected = true)).screen)
        assertEquals(Screen.UNKNOWN, instagram(node("row_feed_profile_header"), node("feed_tab"), node("direct_tab")).screen)
    }

    @Test fun `visible viewer overlays Direct selected tab`() {
        assertEquals(Screen.REEL_VIEWER, instagram(node("direct_tab", selected = true), node("clips_viewer_view_pager")).screen)
    }

    @Test fun `conversation composer is structural language independent fact`() {
        assertEquals(Screen.DM_CONVERSATION, instagram(node("row_thread_composer_edittext")).screen)
    }

    @Test fun `current comment sheet requires its composer and thread input anchors`() {
        // Owner-consented structural evidence: Instagram 459.1.0.56.68, Turkish device.
        assertEquals(Screen.COMMENTS, instagram(node("layout_comment_thread_edittext_multiline"), node("comment_composer_parent_updated")).screen)
        assertEquals(Screen.UNKNOWN, instagram(node("comment_composer_parent_updated")).screen)
        assertEquals(Screen.DM_CONVERSATION, instagram(node("row_thread_composer_edittext")).screen)
    }

    @Test fun `current public profile requires profile header and tab pager structure`() {
        // Structural projection from SM-S711B / API36 / Turkish / Instagram 459.1.0.56.68.
        assertEquals(Screen.PROFILE, instagram(node("profile_header_prominent_name"), node("profile_tab_layout"), node("profile_viewpager")).screen)
        assertEquals(Screen.UNKNOWN, instagram(node("profile_header_prominent_name"), node("profile_tab_layout")).screen)
        assertEquals(Screen.UNKNOWN, instagram(node("profile_tab_layout"), node("profile_viewpager")).screen)
    }

    @Test fun `current public profile offscreen clips grid never establishes Reel viewer`() {
        assertEquals(Screen.PROFILE, instagram(node("profile_header_prominent_name"), node("profile_tab_layout"),
            node("profile_viewpager"), node("clips_grid_recyclerview", Bounds(1080, 1516, 1080, 2200), visible = false)).screen)
    }

    @Test fun `inline shared media does not turn a conversation into a recommended viewer`() {
        val d = instagram(node("row_thread_composer_edittext"), node("clips_viewer_view_pager"))
        assertEquals(Screen.DM_CONVERSATION, d.screen)
        assertEquals(setOf(Feature.DIRECT_MESSAGES), d.features)
    }

    @Test fun `search tab is Explore and does not fabricate Search screen`() {
        assertEquals(Screen.EXPLORE, instagram(node("search_tab", selected = true)).screen)
    }

    @Test fun `generic video and Follow cannot fabricate feed Reel or suggestion`() {
        val d = instagram(node("feed_tab", selected = true), node("video_container"), node("inline_follow_button"))
        assertFalse(Feature.FEED_REELS in d.features)
        assertFalse(Feature.SUGGESTED_POSTS in d.features)
        assertTrue(d.regions.isEmpty())
    }

    @Test fun `Youtube normal video is not Shorts`() {
        val d = YouTubeAdapter().classify(snapshot(node("player_view"), pkg = Packages.YOUTUBE))
        assertEquals(Screen.NORMAL_VIDEO, d.screen)
        assertTrue(d.features.isEmpty())
    }

    @Test fun `YouTube visible Shorts anchor detects player`() {
        val d = YouTubeAdapter().classify(snapshot(node("reel_recycler"), pkg = Packages.YOUTUBE))
        assertEquals(setOf(Feature.SHORTS_PLAYER), d.features)
    }

    @Test fun `invisible Youtube Shorts cache is ignored`() {
        val d = YouTubeAdapter().classify(snapshot(node("reel_watch_fragment_root", visible = false), node("watch_player"), pkg = Packages.YOUTUBE))
        assertEquals(Screen.NORMAL_VIDEO, d.screen)
    }

    @Test fun `resource namespace suffix normalizes consistently`() {
        assertEquals(Screen.REEL_VIEWER, instagram(node("com.instagram.android:id/clips_video_container")).screen)
    }

    @Test fun `foreign resource namespace cannot impersonate a Reel anchor`() {
        assertEquals(Screen.UNKNOWN, instagram(node("other.application:id/clips_video_container")).screen)
    }

    @Test fun `snapshot generation and window survive classification`() {
        val d = instagram(node("clips_tab", selected = true))
        assertEquals(4, d.windowId)
        assertEquals(12L, d.generation)
    }

    @Test fun `traversal is capped for wide trees`() {
        val tree = snapshot(*List(10_000) { node("ordinary_$it") }.toTypedArray())
        assertEquals(VisibleTree.MAX_NODES, VisibleTree.read(tree).size)
    }

    @Test fun `traversal is capped for deep trees`() {
        var n = node("clips_video_container")
        repeat(100) { n = node(children = listOf(n)) }
        val d = InstagramAdapter().classify(snapshot(n))
        assertEquals(Screen.UNKNOWN, d.screen)
    }

    @Test fun `region clipping never returns inverted rectangles`() {
        assertNull(Bounds(0, 0, 10, 10).intersect(Bounds(10, 0, 20, 10)))
        assertEquals(Bounds(5, 5, 10, 10), Bounds(0, 0, 10, 10).intersect(Bounds(5, 5, 15, 15)))
    }

    @Test(expected = IllegalArgumentException::class) fun `adapters reject wrong application namespace`() {
        InstagramAdapter().classify(snapshot(pkg = Packages.YOUTUBE))
    }
}
