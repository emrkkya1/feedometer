package app.feedometer.accessibility

import android.content.Context
import app.feedometer.core.model.Bounds
import app.feedometer.core.model.Detection
import app.feedometer.core.model.WindowSnapshot
import app.feedometer.core.rules.Decision
import app.feedometer.core.enforcement.PartialCover

/** No capture receiver, file writes or diagnostic export exists in a release build. */
@Suppress("UNUSED_PARAMETER")
class ObservationDiagnostics(context: Context, requestObservation: () -> Unit) {
    fun start() = Unit
    fun trace(type: Int, sourceId: String?, index: Int, dx: Int, dy: Int, screen: String, access: String) = Unit
    fun observe(window: WindowSnapshot?, detection: Detection?, decision: Decision?, cover: Bounds?, partials: List<PartialCover> = emptyList()) = Unit
    fun close() = Unit
}
