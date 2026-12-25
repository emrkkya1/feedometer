package app.feedometer.accessibility

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import app.feedometer.R
import app.feedometer.brand.BrandIdentity
import app.feedometer.core.enforcement.*

/** Independent native windows: each owns exactly its target rectangle, not the rest of the screen. */
class PartialOverlays(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private data class Mounted(val view: View, val cover: PartialCover, val dark: Boolean)
    private val mounted = mutableMapOf<PartialCoverKind, Mounted>()
    private val expire = Runnable { hide() }

    fun hideFeed() = remove(PartialCoverKind.HOME_FEED)

    @SuppressLint("RtlHardcoded") // Physical screen coordinates from accessibility, including RTL.
    fun show(covers: List<PartialCover>) {
        val dark = service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        mounted.keys.filter { kind -> covers.none { it.kind == kind } }.toList().forEach(::remove)
        for (cover in covers) {
            if (cover.bounds.isEmpty) continue
            val old = mounted[cover.kind]
            if (old?.cover == cover && old.dark == dark) continue
            if (old != null && old.dark == dark) {
                // Geometry changes must not tear down/recreate the native window.
                val params = old.view.layoutParams as WindowManager.LayoutParams
                params.width = cover.bounds.width; params.height = cover.bounds.height
                params.x = cover.bounds.left; params.y = cover.bounds.top
                try {
                    wm.updateViewLayout(old.view, params)
                    mounted[cover.kind] = old.copy(cover = cover)
                    continue
                } catch (_: RuntimeException) { remove(cover.kind) }
            } else remove(cover.kind)
            val view = create(cover.kind, dark)
            val params = WindowManager.LayoutParams(cover.bounds.width, cover.bounds.height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = cover.bounds.left; y = cover.bounds.top
                title = "Feedometer:${cover.kind.name}"
                if (android.os.Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                if (android.os.Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
            }
            try { wm.addView(view, params); mounted[cover.kind] = Mounted(view, cover, dark) }
            catch (_: RuntimeException) { if (view.parent != null) try { wm.removeViewImmediate(view) } catch (_: RuntimeException) { } }
        }
        handler.removeCallbacks(expire)
        if (mounted.isNotEmpty()) handler.postDelayed(expire, 2_500)
    }

    private fun create(kind: PartialCoverKind, dark: Boolean): View = FrameLayout(service).apply {
        // Consuming the whole rectangle is essential: a decorative icon alone leaks taps around it.
        isClickable = true
        isFocusable = false
        setOnTouchListener { _, _ -> true }
        if (kind in setOf(PartialCoverKind.REELS_BUTTON, PartialCoverKind.SHORTS_BUTTON)) {
            // Instagram 459's dark floating navigation surface was measured on the
            // consented device: RGB(26,28,31), not pure black. No runtime screenshots.
            background = GradientDrawable().apply {
                setColor(if (kind == PartialCoverKind.SHORTS_BUTTON) {
                    if (dark) 0xFF363636.toInt() else 0xFFF2F2F2.toInt()
                } else if (dark) BrandIdentity.Charcoal else Color.WHITE)
                cornerRadius = dp(30).toFloat()
            }
            contentDescription = service.getString(if (kind == PartialCoverKind.SHORTS_BUTTON) R.string.shorts_button_covered else R.string.reels_button_covered)
            addView(MeterMark(service, if (dark) BrandIdentity.Cyan else BrandIdentity.CyanOnLight), FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER))
        } else {
            // Opaque surface, not a translucent scrim/card: no feed content shows through.
            // The visible bottom ends 8 dp above navigation. Keep the measured
            // touch window intact so the decorative gap/corners cannot leak taps.
            val bottomRadius = dp(24).toFloat()
            background = InsetDrawable(GradientDrawable().apply {
                setColor(if (dark) BrandIdentity.Charcoal else Color.WHITE)
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, bottomRadius, bottomRadius, bottomRadius, bottomRadius)
            }, 0, 0, 0, dp(8))
            setPadding(0, 0, 0, dp(8))
            contentDescription = service.getString(if (kind == PartialCoverKind.EXPLORE_GRID) R.string.explore_covered else R.string.home_feed_covered)
            addView(LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(dp(22), dp(24), dp(22), dp(24))
                addView(MeterMark(service, if (dark) BrandIdentity.Cyan else BrandIdentity.CyanOnLight), LinearLayout.LayoutParams(dp(42), dp(42)).apply { gravity = Gravity.CENTER; bottomMargin = dp(8) })
                addView(BrandIdentity.wordmarkView(service, if (dark) BrandIdentity.Cyan else BrandIdentity.CyanOnLight),
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { bottomMargin = dp(22) })
                addView(TextView(service).apply {
                    text = service.getString(if (kind == PartialCoverKind.EXPLORE_GRID) R.string.explore_paused else R.string.feed_paused); textSize = 20f; gravity = Gravity.CENTER
                    setTextColor(if (dark) 0xFFE4E7EB.toInt() else 0xFF202528.toInt())
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                })
                addView(TextView(service).apply {
                    text = service.getString(if (kind == PartialCoverKind.EXPLORE_GRID) R.string.explore_paused_hint else R.string.feed_paused_hint); textSize = 14f; gravity = Gravity.CENTER
                    setPadding(0, dp(10), 0, 0)
                    setTextColor(if (dark) 0xFFBBC3CA.toInt() else 0xFF536065.toInt())
                })
            }, FrameLayout.LayoutParams(dp(264), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }
    }

    private fun remove(kind: PartialCoverKind) {
        val item = mounted.remove(kind) ?: return
        if (item.view.parent != null) try { wm.removeViewImmediate(item.view) } catch (_: RuntimeException) { }
    }
    fun hide() { handler.removeCallbacks(expire); mounted.keys.toList().forEach(::remove) }
    private fun dp(value: Int) = (value * service.resources.displayMetrics.density).toInt()
}

internal class MeterMark(context: android.content.Context, color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 7f; strokeCap = Paint.Cap.ROUND }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = minOf(width, height) / 108f
        canvas.save(); canvas.translate((width - scale * 108) / 2, (height - scale * 108) / 2); canvas.scale(scale, scale)
        canvas.drawArc(RectF(19f, 17f, 89f, 87f), 135f, 270f, false, paint)
        canvas.drawLine(43f, 42f, 65f, 42f, paint); canvas.drawLine(43f, 54f, 56f, 54f, paint)
        canvas.drawLine(54f, 70f, 71f, 53f, paint)
        canvas.restore()
    }
}
