package app.feedometer.core.tracking

/** A pager's visible range is not a count. Only a changed settled item is counted. */
class PagerCounter {
    private var windowId: Int? = null
    private var index: Int? = null

    fun observe(window: Int, itemIndex: Int?, viewerPager: Boolean, commentsOpen: Boolean): Int {
        if (!viewerPager || commentsOpen || itemIndex == null || itemIndex < 0) return 0
        if (windowId != window) {
            windowId = window
            index = itemIndex
            return 1
        }
        val previous = index
        index = itemIndex
        return if (previous != itemIndex) 1 else 0
    }

    fun reset() {
        windowId = null
        index = null
    }
}
