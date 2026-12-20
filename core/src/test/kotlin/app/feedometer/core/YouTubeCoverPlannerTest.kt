package app.feedometer.core

import app.feedometer.core.enforcement.*
import app.feedometer.core.model.*
import app.feedometer.core.detection.YouTubeAdapter
import org.junit.Assert.*
import org.junit.Test

class YouTubeCoverPlannerTest {
    private val bounds = Bounds(0, 0, 1080, 2340)
    private fun window(ids: List<String>) = WindowSnapshot(Packages.YOUTUBE, 1, bounds, UiNode(bounds = bounds,
        children = ids.mapIndexed { i, id -> UiNode("${Packages.YOUTUBE}:id/$id", Bounds(i * 200, 2100, i * 200 + 190, 2240)) }), 1)
    @Test fun onlyMeasuredShortsButtonIsCovered() {
        val w = window(listOf("home_tab", "shorts_tab", "subscriptions_tab"))
        val d = YouTubeAdapter().classify(w)
        val covers = YouTubeCoverPlanner.plan(w, d, bounds, true)
        assertEquals(listOf(PartialCover(PartialCoverKind.SHORTS_BUTTON, Bounds(200, 2100, 390, 2240))), covers)
        assertTrue(YouTubeCoverPlanner.plan(w, d, bounds, false).isEmpty())
    }
    @Test fun rejectsLoneOffscreenAndStaleTargets() {
        val w = window(listOf("shorts_tab"))
        assertTrue(YouTubeCoverPlanner.plan(w, YouTubeAdapter().classify(w), bounds, true).isEmpty())
        val row = window(listOf("home_tab", "shorts_tab", "subscriptions_tab"))
        assertTrue(YouTubeCoverPlanner.plan(row, YouTubeAdapter().classify(row).copy(generation = 2), bounds, true).isEmpty())
        assertTrue(YouTubeCoverPlanner.plan(row, YouTubeAdapter().classify(row), Bounds(0, 0, 1080, 1800), true).isEmpty())
    }
}
