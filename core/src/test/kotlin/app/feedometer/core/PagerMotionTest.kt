package app.feedometer.core

import app.feedometer.core.tracking.PagerMotion
import org.junit.Assert.*
import org.junit.Test

class PagerMotionTest {
    @Test fun `first static index is a baseline not a swipe`() {
        val motion = PagerMotion()
        assertFalse(motion.observe(0, 0, 0, 2000, 1000, 1000))
        assertTrue(motion.observe(1, 0, 0, 2000, 1200, 1200))
    }

    @Test fun `unchanged index cannot count repeatedly from animation deltas`() {
        val motion = PagerMotion()
        motion.observe(0, 0, 0, 2000, 1000, 1000)
        assertTrue(motion.observe(1, 0, 900, 2000, 1500, 1500))
        assertFalse(motion.observe(1, 0, 900, 2000, 1600, 1600))
    }

    @Test fun `distance fallback ignores entry layout horizontal motion and duplicate delivery`() {
        val motion = PagerMotion()
        assertFalse(motion.observe(null, 0, 900, 2000, 100, 100))
        assertFalse(motion.observe(null, 1000, 900, 2000, 1000, 1000))
        assertTrue(motion.observe(null, 0, 900, 2000, 1500, 1500))
        assertFalse(motion.observe(null, 0, 900, 2000, 1600, 1600))
    }

    @Test fun `reset never compares index against a previous viewer`() {
        val motion = PagerMotion()
        motion.observe(9, 0, 0, 2000, 1000, 1000)
        motion.reset()
        assertFalse(motion.observe(0, 0, 0, 2000, 2000, 2000))
    }
}
