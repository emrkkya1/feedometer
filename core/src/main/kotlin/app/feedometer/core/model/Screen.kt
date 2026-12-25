package app.feedometer.core.model

data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val isEmpty: Boolean get() = width == 0 || height == 0

    fun intersect(other: Bounds): Bounds? {
        val clipped = Bounds(maxOf(left, other.left), maxOf(top, other.top), minOf(right, other.right), minOf(bottom, other.bottom))
        return clipped.takeUnless { it.isEmpty }
    }
}

enum class Screen {
    HOME_FEED, FOLLOWING_FEED, SUGGESTED_POSTS, REELS_TAB, REEL_VIEWER,
    DM_INBOX, DM_CONVERSATION, EXPLORE, SEARCH, STORY_VIEWER, PROFILE,
    COMMENTS, SHORTS_TAB, SHORTS_PLAYER, NORMAL_VIDEO, UNKNOWN,
}

enum class Feature {
    REELS_TAB, REEL_VIEWER, FEED_REELS, HOME_FEED, SUGGESTED_POSTS,
    SUGGESTED_ACCOUNTS, EXPLORE, STORIES, SEARCH, PROFILE_POSTS, DIRECT_MESSAGES,
    SHORTS_TAB, SHORTS_PLAYER, SHORTS_SHELF, HOME_RECOMMENDATIONS,
    RELATED_RECOMMENDATIONS, COMMENTS, FOR_YOU, VIDEO_FEED, SPOTLIGHT,
}

/** No message, caption, account name or raw accessibility text is kept in a snapshot. */
data class UiNode(
    val resourceId: String? = null,
    val bounds: Bounds,
    val visible: Boolean = true,
    val selected: Boolean = false,
    val children: List<UiNode> = emptyList(),
    val focused: Boolean = false,
)

data class WindowSnapshot(
    val packageName: String,
    val windowId: Int,
    val viewport: Bounds,
    val root: UiNode,
    val generation: Long,
)

data class Detection(
    val packageName: String,
    val screen: Screen,
    val features: Set<Feature> = emptySet(),
    val regions: Map<Feature, Bounds> = emptyMap(),
    val evidence: Set<String> = emptySet(),
    val windowId: Int,
    val generation: Long,
)

object Packages {
    const val INSTAGRAM = "com.instagram.android"
    const val YOUTUBE = "com.google.android.youtube"
}
