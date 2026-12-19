package app.feedometer.core

import app.feedometer.core.enforcement.*
import app.feedometer.core.model.*
import org.junit.Assert.*
import org.junit.Test

class InstagramCoverPlannerTest {
    private val screen = Bounds(0, 0, 1080, 2340)
    private fun node(id: String, bounds: Bounds, visible: Boolean = true) = UiNode("${Packages.INSTAGRAM}:id/$id", bounds, visible)
    private val bar = listOf(node("feed_tab", Bounds(68, 2152, 256, 2287)), node("clips_tab", Bounds(256, 2152, 445, 2287)), node("direct_tab", Bounds(445, 2152, 634, 2287)), node("search_tab", Bounds(634, 2152, 823, 2287)), node("profile_tab", Bounds(823, 2152, 1012, 2287)))
    private fun window(extra: List<UiNode> = emptyList(), tabs: List<UiNode> = bar) = WindowSnapshot(Packages.INSTAGRAM, 1, screen, UiNode(bounds = screen, children = tabs + extra), 1)
    private fun detection(surface: Screen = Screen.HOME_FEED) = Detection(Packages.INSTAGRAM, surface, windowId = 1, generation = 1)
    private val header = node("action_bar_title_view", Bounds(136, 118, 944, 255))

    @Test fun `unselected Reels button can be covered before entry without covering adjacent tabs`() {
        val covers = InstagramCoverPlanner.plan(window(), detection(), screen, false, true)
        assertEquals(listOf(PartialCover(PartialCoverKind.REELS_BUTTON, Bounds(256, 2152, 445, 2287))), covers)
        for (tab in bar.filterNot { it.resourceId?.endsWith("clips_tab") == true }) assertNull(covers.single().bounds.intersect(tab.bounds))
    }
    @Test fun `feed cover preserves measured header and complete navigation row`() {
        val covers = InstagramCoverPlanner.plan(window(listOf(header)), detection(), screen, true, true)
        assertEquals(Bounds(0, 255, 1080, 2152), covers.first().bounds)
        assertEquals(2, covers.size)
    }
    @Test fun `verified Stories tray remains outside feed cover`() {
        val tray = node("reels_tray_container", Bounds(0, 255, 1080, 570))
        assertEquals(570, InstagramCoverPlanner.plan(window(listOf(header, tray)), detection(), screen, true, false).single().bounds.top)
    }
    @Test fun `hidden Stories tray never reserves unverified space`() {
        val tray = node("reels_tray_container", Bounds(0, 255, 1080, 570), false)
        assertEquals(255, InstagramCoverPlanner.plan(window(listOf(header, tray)), detection(), screen, true, false).single().bounds.top)
    }
    @Test fun `unnamed current Stories row requires repeated avatar cells ending before first post`() {
        val row = listOf(node("outer_container", Bounds(0, 254, 294, 636)), node("avatar_image_view", Bounds(37, 324, 256, 543)),
            node("outer_container", Bounds(294, 254, 588, 636)), node("avatar_image_view", Bounds(331, 324, 550, 543)),
            node("row_feed_profile_header", Bounds(0, 636, 1080, 782)))
        assertEquals(636, InstagramCoverPlanner.plan(window(listOf(header) + row), detection(), screen, true, false).single().bounds.top)
        assertEquals(255, InstagramCoverPlanner.plan(window(listOf(header) + row.take(2) + row.last()), detection(), screen, true, false).single().bounds.top)
    }
    @Test fun `no Home cover over messages profile story or comments`() {
        for (surface in listOf(Screen.DM_CONVERSATION, Screen.PROFILE, Screen.STORY_VIEWER, Screen.COMMENTS, Screen.REEL_VIEWER, Screen.UNKNOWN)) {
            assertTrue(InstagramCoverPlanner.plan(window(listOf(header)), detection(surface), screen, true, false).isEmpty())
        }
    }
    @Test fun `a lone clips id is not sufficient proof of a navigation target`() {
        assertTrue(InstagramCoverPlanner.plan(window(tabs = listOf(bar[1])), detection(), screen, false, true).isEmpty())
    }
    @Test fun `missing header does not fabricate feed region`() {
        assertTrue(InstagramCoverPlanner.plan(window(), detection(), screen, true, false).isEmpty())
    }
    @Test fun `offscreen tab and stale generation never produce overlays`() {
        assertTrue(InstagramCoverPlanner.plan(window(), detection().copy(generation = 2), screen, true, true).isEmpty())
        val displaced = bar.map { it.copy(bounds = Bounds(it.bounds.left + 1200, it.bounds.top, it.bounds.right + 1200, it.bounds.bottom)) }
        assertTrue(InstagramCoverPlanner.plan(window(tabs = displaced), detection(), screen, false, true).isEmpty())
    }
    @Test fun `different app or window cannot reuse geometry`() {
        assertTrue(InstagramCoverPlanner.plan(window().copy(packageName = Packages.YOUTUBE), detection(), screen, true, true).isEmpty())
        assertTrue(InstagramCoverPlanner.plan(window(), detection().copy(windowId = 9), screen, true, true).isEmpty())
    }
    @Test fun `keyboard covering navigation invalidates precise tab placement`() {
        assertTrue(InstagramCoverPlanner.plan(window(listOf(header)), detection(), Bounds(0, 97, 1080, 1500), true, true).isEmpty())
    }
}
