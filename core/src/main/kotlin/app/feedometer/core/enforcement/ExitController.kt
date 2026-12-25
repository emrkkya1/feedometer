package app.feedometer.core.enforcement

enum class ExitAction { BACK, HOME }

/** Bounded per uninterrupted blocked destination. Never loops global actions.
 * A changed allowed surface/destination resets it; stale callbacks are not scheduled. */
class ExitController {
    private var key: String? = null
    private var attemptedAt = 0L
    private var attempts = 0
    fun reset() { key = null; attempts = 0 }
    fun next(destination: String, wholeApp: Boolean, now: Long): ExitAction? {
        if (key != destination) { key = destination; attempts = 0 }
        if (attempts > 0 && now - attemptedAt < 800) return null
        if (attempts >= 2) return null
        val action = if (wholeApp || attempts > 0) ExitAction.HOME else ExitAction.BACK
        attemptedAt = now; attempts++
        return action
    }
}
