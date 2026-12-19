package app.feedometer.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Shared geometry; app Theme.kt/BrandIdentity provide contrast-aware color and type tokens. */
object FmTokens {
    val TouchTarget = 48.dp
    val FieldHeight = 52.dp
    val ControlShape = RoundedCornerShape(10.dp)
    val PopoverShape = RoundedCornerShape(12.dp)
    val ItemShape = RoundedCornerShape(8.dp)
    val PopoverInset = 4.dp
    val ContentGap = 8.dp
}
