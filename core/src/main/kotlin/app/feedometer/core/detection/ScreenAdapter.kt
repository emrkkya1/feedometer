package app.feedometer.core.detection

import app.feedometer.core.model.Detection
import app.feedometer.core.model.WindowSnapshot

interface ScreenAdapter {
    val packageName: String
    fun classify(window: WindowSnapshot): Detection
}
