package app.feedometer.brand

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import app.feedometer.R

/** Shared identity for Compose and service-owned native views. No downloadable fonts. */
object BrandIdentity {
    const val Wordmark = "feedometer"
    val Cyan = 0xFF68E5F5.toInt()
    val CyanInk = 0xFF0A2A30.toInt()
    val CyanOnLight = 0xFF006879.toInt()
    val Charcoal = 0xFF1A1C1F.toInt()
    @Volatile private var cachedTypeface: Typeface? = null

    fun typeface(context: Context): Typeface = cachedTypeface ?: synchronized(this) {
        cachedTypeface ?: requireNotNull(ResourcesCompat.getFont(context, R.font.syne_extra_bold)).also { cachedTypeface = it }
    }

    /** Auto-size only the brand lockup, never informational or actionable text. */
    fun wordmarkView(context: Context, color: Int = Cyan) = TextView(context).apply {
        text = Wordmark
        contentDescription = context.getString(R.string.app_name)
        typeface = typeface(context)
        setTextColor(color)
        gravity = Gravity.CENTER
        maxLines = 1
        includeFontPadding = false
        setAutoSizeTextTypeUniformWithConfiguration(12, 28, 1, TypedValue.COMPLEX_UNIT_SP)
    }
}
