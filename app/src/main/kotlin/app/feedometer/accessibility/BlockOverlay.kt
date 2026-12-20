package app.feedometer.accessibility

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.feedometer.R
import app.feedometer.brand.BrandIdentity
import app.feedometer.core.model.Bounds
import app.feedometer.core.model.Feature
import app.feedometer.core.rules.Decision
import app.feedometer.core.rules.Reason

/** Non-focusable, leased app cover. System controls remain outside the interception region. */
class BlockOverlay(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var view: ScrollView? = null
    private var title: TextView? = null
    private var detail: TextView? = null
    private var primary: Button? = null
    private var secondary: Button? = null
    private var lastBounds: Bounds? = null
    private val expiry = Runnable { hide() }

    @SuppressLint("RtlHardcoded") // Physical accessibility coordinates, also in RTL.
    fun show(bounds: Bounds, decision: Decision) {
        if (decision == Decision.Allow || bounds.width < dp(120) || bounds.height < dp(100)) { hide(); return }
        try {
            val existing = view ?: create().also { view = it }
            val heading = when (decision) {
                is Decision.Wait -> R.string.block_wait_title
                is Decision.Block -> if (decision.reason == Reason.WEBSITE) R.string.website_blocked else when (decision.feature) {
                    null -> R.string.block_app_title
                    Feature.REELS_TAB, Feature.REEL_VIEWER, Feature.FEED_REELS -> R.string.block_reels_title
                    Feature.SHORTS_TAB, Feature.SHORTS_PLAYER, Feature.SHORTS_SHELF -> R.string.block_shorts_title
                    else -> R.string.block_feature_title
                }
                else -> R.string.block_app_title
            }
            val explanation = when (decision) {
                is Decision.Wait -> ((decision.remainingMillis + 999) / 1000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt().let {
                    service.resources.getQuantityString(R.plurals.overlay_delay, it, it)
                }
                is Decision.Block -> service.getString(when (decision.reason) {
                    Reason.FOCUS -> R.string.block_focus_body
                    Reason.WEBSITE -> R.string.website_blocked_hint
                    Reason.ORIGIN -> R.string.block_origin_body
                    Reason.NEXT_REEL -> R.string.block_next_body
                    Reason.DAILY_TIME, Reason.HOURLY_TIME, Reason.SESSION_TIME, Reason.OPEN_COUNT, Reason.ITEM_COUNT -> R.string.block_limit_body
                    else -> R.string.block_rule_body
                })
                else -> ""
            }
            update(title, service.getString(heading))
            update(detail, explanation)
            val leaveFirst = decision is Decision.Wait || (decision is Decision.Block && decision.feature == null && decision.reason != Reason.WEBSITE)
            primary?.let { bindAction(it, leaveFirst) }
            secondary?.let { bindAction(it, !leaveFirst) }
            if (lastBounds != bounds || existing.parent == null) {
                val p = WindowManager.LayoutParams(bounds.width, bounds.height,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT).apply {
                    gravity = Gravity.TOP or Gravity.LEFT
                    x = bounds.left; y = bounds.top
                    title = service.getString(R.string.app_name)
                    if (android.os.Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    if (android.os.Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
                }
                if (existing.parent == null) wm.addView(existing, p) else wm.updateViewLayout(existing, p)
                lastBounds = bounds
            }
            handler.removeCallbacks(expiry)
            handler.postDelayed(expiry, 2_500)
        } catch (_: RuntimeException) { hide() }
    }

    private fun create() = ScrollView(service).apply {
        setBackgroundColor(BrandIdentity.Charcoal)
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        isClickable = true
        addView(LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(32), dp(24), dp(32))
            addView(MeterMark(service, BrandIdentity.Cyan).apply {
                importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(dp(56), dp(56)).apply { bottomMargin = dp(8) })
            addView(BrandIdentity.wordmarkView(service), contentParams().apply { height = dp(46); bottomMargin = dp(28) })
            title = TextView(service).apply {
                setTextColor(0xFFE4E7EB.toInt()); textSize = 28f; gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            }.also { addView(it, contentParams()) }
            detail = TextView(service).apply {
                setTextColor(0xFFBBC3CA.toInt()); textSize = 15f; gravity = Gravity.CENTER
                setLineSpacing(dp(4).toFloat(), 1f)
                setPadding(0, dp(14), 0, dp(30))
            }.also { addView(it, contentParams()) }
            primary = actionButton(true).also { addView(it, contentParams()) }
            secondary = actionButton(false).also { addView(it, contentParams().apply { topMargin = dp(10) }) }
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun contentParams() = LinearLayout.LayoutParams(
        minOf(dp(320), (service.resources.displayMetrics.widthPixels - dp(48)).coerceAtLeast(dp(72))),
        ViewGroup.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL }

    private fun actionButton(emphasized: Boolean) = Button(service).apply {
        isAllCaps = false; textSize = 15f
        setTextColor(if (emphasized) BrandIdentity.CyanInk else 0xFFE4E7EB.toInt())
        elevation = 0f; minHeight = dp(52)
        setPadding(dp(18), dp(12), dp(18), dp(12))
        background = RippleDrawable(ColorStateList.valueOf(0x330A2A30), GradientDrawable().apply {
            setColor(if (emphasized) BrandIdentity.Cyan else 0xFF25282D.toInt())
            cornerRadius = dp(16).toFloat()
        }, null)
    }

    private fun bindAction(button: Button, leave: Boolean) {
        update(button, service.getString(if (leave) R.string.leave_app else R.string.go_back))
        button.setOnClickListener {
            service.performGlobalAction(if (leave) AccessibilityService.GLOBAL_ACTION_HOME else AccessibilityService.GLOBAL_ACTION_BACK)
        }
    }
    private fun update(view: TextView?, text: String) { if (view?.text?.toString() != text) view?.text = text }

    fun hide() {
        handler.removeCallbacks(expiry)
        val old = view
        view = null; title = null; detail = null; primary = null; secondary = null; lastBounds = null
        if (old?.parent != null) try { wm.removeViewImmediate(old) } catch (_: RuntimeException) { }
    }
    private fun dp(value: Int) = (value * service.resources.displayMetrics.density).toInt()
}
