package app.feedometer.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

internal class FmPopoverPosition(private val margin: Int, private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val preferredX = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left else anchorBounds.right - popupContentSize.width
        val x = preferredX.coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
        val below = anchorBounds.bottom + gap
        val preferredY = if (below + popupContentSize.height <= windowSize.height - margin) below else anchorBounds.top - gap - popupContentSize.height
        val y = preferredY.coerceIn(margin, (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin))
        return IntOffset(x, y)
    }
}

/** Focusable anchored popup with outside/Back dismissal, scrolling and keyboard navigation. */
@Composable
fun FmPopover(expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    if (!expanded) return
    // Handle Back at the owner and consume the popup's full key sequence. Some
    // OEMs otherwise deliver the release to the owner after removing the popup.
    BackHandler { onDismissRequest() }
    val density = LocalDensity.current
    val position = remember(density) { with(density) { FmPopoverPosition(8.dp.roundToPx(), 4.dp.roundToPx()) } }
    Popup(popupPositionProvider = position, onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true, dismissOnBackPress = false, dismissOnClickOutside = true)) {
        val focus = LocalFocusManager.current
        val initialFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { initialFocus.requestFocus() }
        val colors = MaterialTheme.colorScheme
        val shape = FmTokens.PopoverShape
        Column(modifier.widthIn(min = 180.dp, max = 300.dp).width(IntrinsicSize.Max).heightIn(max = 360.dp).shadow(6.dp, shape).clip(shape)
            .background(colors.surfaceVariant).border(1.dp, colors.outlineVariant, shape)
            .focusRequester(initialFocus).onPreviewKeyEvent { event ->
                if (event.key == Key.Back) {
                    if (event.type == KeyEventType.KeyUp) onDismissRequest()
                    true
                } else if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                    Key.DirectionDown -> focus.moveFocus(FocusDirection.Next)
                    Key.DirectionUp -> focus.moveFocus(FocusDirection.Previous)
                    Key.Escape -> { onDismissRequest(); true }
                    else -> false
                }
            }.focusable().verticalScroll(rememberScrollState()).padding(FmTokens.PopoverInset), content = content)
    }
}

@Composable
fun FmMenuItem(text: @Composable () -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier,
    selected: Boolean? = null, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = FmTokens.ItemShape
    Row(modifier.fillMaxWidth().heightIn(min = FmTokens.TouchTarget).clip(shape)
        .semantics { if (selected != null) this.selected = selected }
        .background(if (selected == true || focused || pressed) colors.primary.copy(alpha = .10f) else androidx.compose.ui.graphics.Color.Transparent)
        .clickable(interaction, null, enabled, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CompositionLocalProvider(LocalContentColor provides (if (selected == true) colors.primary else colors.onSurface).copy(alpha = if (enabled) 1f else .38f)) {
            Box(Modifier.weight(1f)) { ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text() } }
            if (selected == true) androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(app.feedometer.R.drawable.lucide_check), null, Modifier.size(17.dp))
        }
    }
}
