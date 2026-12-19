package app.feedometer.accessibility

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.AtomicFile
import androidx.core.content.ContextCompat
import app.feedometer.core.model.Bounds
import app.feedometer.core.model.Detection
import app.feedometer.core.model.Packages
import app.feedometer.core.model.UiNode
import app.feedometer.core.model.WindowSnapshot
import app.feedometer.core.rules.Decision
import app.feedometer.core.enforcement.PartialCover
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

/** Shell-only, explicitly requested structural capture. This class is absent from release source. */
class ObservationDiagnostics(private val context: Context, private val requestObservation: () -> Unit) {
    private val pending = AtomicReference<String?>(null)
    private var registered = false
    private val recent = ArrayDeque<JSONObject>()
    fun trace(type: Int, sourceId: String?, index: Int, dx: Int, dy: Int, screen: String, access: String) {
        recent.addLast(JSONObject().put("elapsed", android.os.SystemClock.elapsedRealtime()).put("type", type)
            .put("sourceId", sourceId ?: JSONObject.NULL).put("index", index).put("dx", dx).put("dy", dy)
            .put("screen", screen).put("reelAccess", access))
        while (recent.size > 40) recent.removeFirst()
    }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val tag = intent?.getStringExtra("tag") ?: return
            if (!tag.matches(Regex("[a-z0-9_-]{1,48}"))) return
            pending.set(tag)
            requestObservation()
        }
    }

    fun start() {
        if (registered) return
        ContextCompat.registerReceiver(context, receiver, IntentFilter("app.feedometer.DEBUG_CAPTURE"),
            Manifest.permission.DUMP, null, ContextCompat.RECEIVER_EXPORTED)
        registered = true
    }

    /** Called only by the serialized accessibility worker, never the event callback. */
    fun observe(window: WindowSnapshot?, detection: Detection?, decision: Decision?, cover: Bounds?, partials: List<PartialCover> = emptyList()) {
        val tag = pending.getAndSet(null) ?: return
        val json = JSONObject().put("schemaVersion", 1).put("tag", tag)
            .put("capturedAtEpochMillis", System.currentTimeMillis())
            .put("recentStructuralEvents", JSONArray(recent.toList()))
        val supported = window?.packageName in setOf(Packages.INSTAGRAM, Packages.YOUTUBE)
        if (supported && window != null && detection != null) {
            json.put("status", "captured").put("package", window.packageName)
                .put("appVersion", context.packageManager.getPackageInfo(window.packageName, 0).versionName)
                .put("androidApi", android.os.Build.VERSION.SDK_INT)
                .put("locale", Locale.getDefault().toLanguageTag())
                .put("screen", detection.screen.name)
                .put("features", JSONArray(detection.features.map { it.name }))
                .put("generation", window.generation).put("windowId", window.windowId)
                .put("viewport", bounds(window.viewport))
                .put("decision", when (decision) {
                    is Decision.Block -> "BLOCK:${decision.reason}:${decision.feature}"
                    is Decision.Wait -> "WAIT"
                    else -> "ALLOW"
                })
                .put("coverBounds", cover?.let(::bounds) ?: JSONObject.NULL)
                .put("partialCovers", JSONArray(partials.map { JSONObject().put("kind", it.kind.name).put("bounds", bounds(it.bounds)) }))
                .put("root", node(window.root))
        } else json.put("status", "not_supported_application")
        val directory = File(context.cacheDir, "structural-diagnostics").apply { mkdirs() }
        val file = AtomicFile(File(directory, "latest.json"))
        val stream = file.startWrite()
        try {
            stream.write(json.toString(2).toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    private fun bounds(rect: Bounds) = JSONArray(listOf(rect.left, rect.top, rect.right, rect.bottom))
    private fun node(value: UiNode): JSONObject = JSONObject()
        .put("id", value.resourceId ?: JSONObject.NULL)
        .put("bounds", bounds(value.bounds))
        .put("visible", value.visible).put("selected", value.selected)
        .put("children", JSONArray(value.children.map(::node)))

    fun close() {
        pending.set(null)
        if (registered) {
            context.unregisterReceiver(receiver)
            registered = false
        }
    }
}
