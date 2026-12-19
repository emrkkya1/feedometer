package app.feedometer.core.tracking

import kotlin.math.abs

/** Consumes only events whose direct source is the verified viewer pager, never a descendant list. */
class PagerMotion {
    private var index: Int? = null
    private var lastDistanceAdvance: Long? = null

    fun observe(itemIndex: Int?, dx: Int, dy: Int, height: Int, ageMillis: Long, elapsedMillis: Long): Boolean {
        val valid = itemIndex?.takeIf { it >= 0 }
        val before = index
        if (valid != null) index = valid
        if (valid != null && before != null) return valid != before
        val vertical = height > 0 && abs(dy.toLong()) > height / 3 && abs(dy.toLong()) > abs(dx.toLong())
        if (!vertical || ageMillis <= 350) return false
        if (lastDistanceAdvance?.let { elapsedMillis - it < 500 } == true) return false
        lastDistanceAdvance = elapsedMillis
        return true
    }

    fun reset() { index = null; lastDistanceAdvance = null }
}
