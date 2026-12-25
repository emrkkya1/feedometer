package app.feedometer.core

import app.feedometer.core.detection.InstagramAdapter
import app.feedometer.core.enforcement.*
import app.feedometer.core.model.*
import org.junit.Assert.*
import org.junit.Test

class ExploreCoverTest {
    private val display = Bounds(0, 0, 1080, 2400)
    private fun node(id: String, bounds: Bounds, focused: Boolean = false, selected: Boolean = false) = UiNode("${Packages.INSTAGRAM}:id/$id", bounds, focused = focused, selected = selected)
    private val tabs = listOf("feed_tab", "clips_tab", "direct_tab", "search_tab", "profile_tab").mapIndexed { i, id -> node(id, Bounds(i * 200, 2200, i * 200 + 190, 2320), selected = id == "search_tab") }
    private val field = node("search_edit_text", Bounds(20, 100, 1060, 240))
    private val grid = node("explore_grid", Bounds(0, 260, 1080, 2200))
    private fun window(extra: List<UiNode>) = WindowSnapshot(Packages.INSTAGRAM, 1, display, UiNode(bounds = display, children = tabs + extra), 1)
    private fun covers(w: WindowSnapshot) = InstagramCoverPlanner.plan(w, InstagramAdapter().classify(w), display, false, false, true)
    @Test fun coversOnlyGridLeavingSearchAndNavigation() {
        val w = window(listOf(field, grid))
        assertEquals(Screen.EXPLORE, InstagramAdapter().classify(w).screen)
        val cover = covers(w).single()
        assertEquals(PartialCoverKind.EXPLORE_GRID, cover.kind)
        assertEquals(Bounds(0, 260, 1080, 2200), cover.bounds)
        assertNull(cover.bounds.intersect(field.bounds))
        tabs.forEach { assertNull(cover.bounds.intersect(it.bounds)) }
    }
    @Test fun focusedSearchAndResultsAlwaysWinCachedExplore() {
        for (extra in listOf(listOf(field.copy(focused = true), grid), listOf(field, grid, node("search_results_list", Bounds(0, 260, 1080, 2200))))) {
            val w = window(extra)
            assertEquals(Screen.SEARCH, InstagramAdapter().classify(w).screen)
            assertTrue(covers(w).isEmpty())
        }
    }
    @Test fun missingFieldGridOrNavigationCannotFabricateARegion() {
        assertTrue(covers(window(listOf(field))).isEmpty())
        assertTrue(covers(window(listOf(grid))).isEmpty())
        val w = window(listOf(field, grid))
        assertTrue(InstagramCoverPlanner.plan(w, InstagramAdapter().classify(w).copy(generation = 2), display, false, false, true).isEmpty())
    }
    @Test fun measuredCurrentExploreRecyclerNeedsHeaderAndRepeatedCards() {
        val recycler = node("recycler_view", Bounds(0, 240, 1080, 2200))
        val header = node("explore_action_bar", Bounds(0, 90, 1080, 240))
        val cards = listOf(node("grid_card_layout_container", Bounds(0, 240, 350, 650)),
            node("grid_card_layout_container", Bounds(360, 240, 710, 650)))
        assertEquals(Bounds(0, 240, 1080, 2200), covers(window(listOf(field, recycler, header) + cards)).single().bounds)
        assertTrue(covers(window(listOf(field, recycler, header) + cards.take(1))).isEmpty())
        assertTrue(covers(window(listOf(field, recycler) + cards)).isEmpty())
    }
}
