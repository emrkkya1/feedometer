package app.feedometer.core.detection

import app.feedometer.core.model.*

class YouTubeAdapter : ScreenAdapter {
    override val packageName = Packages.YOUTUBE

    override fun classify(window: WindowSnapshot): Detection {
        require(window.packageName == packageName)
        val nodes = VisibleTree.read(window)
        val ids = nodes.mapNotNull { it.id }.toSet()
        val screen = when {
            ids.any { it in setOf("reel_watch_fragment_root", "reel_recycler", "reel_player_page_container") } -> Screen.SHORTS_PLAYER
            "shorts_tab" in nodes.filter { it.selectedPath }.map { it.id } -> Screen.SHORTS_TAB
            "watch_player" in ids || "player_view" in ids -> Screen.NORMAL_VIDEO
            else -> Screen.UNKNOWN
        }
        val features = when (screen) {
            Screen.SHORTS_PLAYER -> setOf(Feature.SHORTS_PLAYER)
            Screen.SHORTS_TAB -> setOf(Feature.SHORTS_TAB)
            else -> emptySet()
        }
        return Detection(packageName, screen, features, evidence = ids, windowId = window.windowId, generation = window.generation)
    }
}
