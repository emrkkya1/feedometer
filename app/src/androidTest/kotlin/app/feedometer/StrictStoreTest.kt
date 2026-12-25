package app.feedometer

import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.core.strict.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Never runs against production: temporary commitments exist only in disposable QA. */
class StrictStoreTest {
    @Test fun pinUnlockGuardsMutationsAndEmergencyWaitCannotBeSkipped() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName.endsWith(".qa")) { "Strict tests require isolatedDeviceTests=true" }
        val app = context.applicationContext as FeedometerApplication
        app.repository.ready.await()
        val store = app.strict
        store.state.first { it.loaded }
        check(!store.state.value.enabled)
        val pin = "482951"
        try {
            store.activate(StrictDuration.UNTIL_UNLOCKED, StrictUnlock.PIN, 60, 5, setOf(LockedAction.EDIT_RULES), pin)
            assertNotEquals(pin, store.state.value.pinHash)
            assertEquals(64, store.state.value.pinHash.length)
            var called = false
            try { store.mutation(LockedAction.EDIT_RULES) { called = true }; fail("Mutation bypassed commitment") } catch (_: IllegalStateException) { }
            assertFalse(called)
            store.mutation(LockedAction.TOGGLE_PAUSE) { called = true }
            assertTrue(called)
            assertFalse(store.unlock("0000"))
            assertTrue(store.state.value.enabled)
            store.beginRecovery(true)
            val first = store.state.value.emergency
            store.beginRecovery(true)
            assertEquals(first, store.state.value.emergency)
            assertFalse(store.unlock(emergency = true))
            assertTrue(store.unlock(pin))
            assertFalse(store.state.value.enabled)
        } finally { if (store.state.value.enabled) store.unlock(pin) }
    }
}
