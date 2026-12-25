package app.feedometer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.VisualTransformation

/** Actual BasicTextField with a static label; no floating-label/outlined-field dependency. */
@Composable
fun FmTextField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    enabled: Boolean = true, readOnly: Boolean = false, singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    isError: Boolean = false, supportingText: String? = null, visualTransformation: VisualTransformation = VisualTransformation.None) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val foreground = colors.onSurface.copy(alpha = if (enabled) 1f else .38f)
    val shape = FmTokens.ControlShape
    BasicTextField(value, onValueChange, modifier.semantics { if (isError) error(supportingText ?: label) },
        enabled = enabled, readOnly = readOnly, singleLine = singleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = foreground), interactionSource = interaction,
        keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, visualTransformation = visualTransformation, cursorBrush = SolidColor(colors.primary),
        decorationBox = { inner ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = if (isError) colors.error else colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else .38f))
                Box(Modifier.fillMaxWidth().heightIn(min = FmTokens.FieldHeight).clip(shape).background(colors.surfaceVariant.copy(alpha = if (enabled) .35f else .15f))
                    .border(if (focused) 2.dp else 1.dp, when { isError -> colors.error; focused -> colors.primary; else -> colors.outlineVariant }, shape)
                    .padding(horizontal = 14.dp, vertical = 13.dp)) { inner() }
                if (supportingText != null) Text(supportingText, style = MaterialTheme.typography.bodySmall, color = if (isError) colors.error else colors.onSurfaceVariant)
            }
        })
}
