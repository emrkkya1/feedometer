package app.feedometer.core

import app.feedometer.core.enforcement.*
import org.junit.Assert.*
import org.junit.Test

class ExitControllerTest {
    @Test fun featureExitsBackThenOneBoundedHomeFallback() {
        val controller = ExitController()
        assertEquals(ExitAction.BACK, controller.next("viewer", false, 0))
        assertNull(controller.next("viewer", false, 799))
        assertEquals(ExitAction.HOME, controller.next("viewer", false, 800))
        assertNull(controller.next("viewer", false, 2000))
        assertNull(controller.next("viewer", false, 100_000))
    }
    @Test fun wholeAppGoesHomeAndDoesNotLoop() {
        val controller = ExitController()
        assertEquals(ExitAction.HOME, controller.next("app", true, 100))
        assertEquals(ExitAction.HOME, controller.next("app", true, 1000))
        assertNull(controller.next("app", true, 2000))
    }
    @Test fun allowedSurfaceResetsForNextRealEntry() {
        val controller = ExitController()
        controller.next("viewer", false, 0)
        controller.reset()
        assertEquals(ExitAction.BACK, controller.next("viewer", false, 100))
        assertEquals(ExitAction.BACK, controller.next("different-app", false, 200))
    }
}
