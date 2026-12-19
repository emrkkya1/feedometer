package app.feedometer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

enum class FmButtonStyle { Primary, Secondary, Quiet, Destructive }

/** Brand controls use Foundation interactions/semantics, not restyled Material widgets. */
@Composable
fun FmButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    style: FmButtonStyle = FmButtonStyle.Primary, contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val fg = when (style) {
        FmButtonStyle.Primary -> colors.onPrimary
        FmButtonStyle.Destructive -> colors.error
        FmButtonStyle.Secondary -> colors.onSurface
        FmButtonStyle.Quiet -> colors.primary
    }.let { if (enabled) it else colors.onSurface.copy(alpha = .38f) }
    val base = when (style) {
        FmButtonStyle.Primary -> colors.primary
        FmButtonStyle.Secondary -> colors.surfaceVariant
        FmButtonStyle.Quiet -> Color.Transparent
        FmButtonStyle.Destructive -> colors.error.copy(alpha = .10f)
    }.let { if (enabled) it else if (style == FmButtonStyle.Quiet) Color.Transparent else colors.onSurface.copy(alpha = .08f) }
    val bg by animateColorAsState(if (pressed && enabled) lerp(base, colors.onSurface, .10f) else base, label = "button")
    val shape = FmTokens.ControlShape
    Row(modifier.defaultMinSize(minWidth = FmTokens.TouchTarget, minHeight = FmTokens.TouchTarget).clip(shape).background(bg)
        .then(if (focused) Modifier.border(2.dp, colors.primary, shape) else Modifier)
        .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(contentPadding), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(color = fg)) { content() }
        }
    }
}

@Composable
fun FmTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp), content: @Composable RowScope.() -> Unit) {
    FmButton(onClick, modifier, enabled, FmButtonStyle.Quiet, contentPadding, content)
}

@Composable
fun FmIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    tonal: Boolean = false, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.sizeIn(minWidth = FmTokens.TouchTarget, minHeight = FmTokens.TouchTarget).clip(shape)
        .background(if (pressed || tonal) colors.surfaceVariant else Color.Transparent)
        .then(if (focused) Modifier.border(2.dp, colors.primary, shape) else Modifier)
        .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface.copy(alpha = if (enabled) 1f else .38f), content = content)
    }
}

@Composable
fun FmSecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    FmButton(onClick, modifier, enabled, FmButtonStyle.Secondary, content = content)
}

@Composable
fun FmTonalIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    FmIconButton(onClick, modifier, enabled, tonal = true, content = content)
}

@Composable
fun FmSelectionBox(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = FmTokens.ControlShape
    Column(modifier.clip(shape).background(colors.surfaceVariant.copy(alpha = .35f))
        .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outlineVariant, shape)
        .clickable(interaction, null, enabled, role = Role.Button, onClick = onClick), content = content)
}

@Composable
fun FmSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val track by animateColorAsState(if (checked) colors.primary else colors.outline.copy(alpha = .45f), label = "switch track")
    val offset by animateDpAsState(if (checked) 20.dp else 3.dp, label = "switch thumb")
    val semantics = if (onCheckedChange == null) Modifier.clearAndSetSemantics { } else Modifier.toggleable(
        checked, interactionSource = interaction, indication = null, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
    Box(modifier.sizeIn(minWidth = FmTokens.TouchTarget, minHeight = FmTokens.TouchTarget).then(semantics), contentAlignment = Alignment.Center) {
        Box(Modifier.size(44.dp, 27.dp).clip(CircleShape).background(track.copy(alpha = if (enabled) 1f else .30f))
            .then(if (focused) Modifier.border(2.dp, colors.onSurface, CircleShape) else Modifier)) {
            // Relative Start offsets mirror correctly in RTL, unlike physical canvas x coordinates.
            Box(Modifier.padding(start = offset, top = 3.dp).size(21.dp).clip(CircleShape)
                .background((if (checked) colors.onPrimary else colors.surface).copy(alpha = if (enabled) 1f else .45f)))
        }
    }
}

@Composable
fun FmCheckbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val semantics = if (onCheckedChange == null) Modifier.clearAndSetSemantics { } else Modifier.toggleable(
        checked, interactionSource = interaction, indication = null, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
    Box(modifier.sizeIn(minWidth = FmTokens.TouchTarget, minHeight = FmTokens.TouchTarget).then(semantics), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(5.dp)
        Box(Modifier.size(21.dp).clip(shape).background(if (checked) colors.primary.copy(alpha = if (enabled) 1f else .30f) else Color.Transparent)
            .border(if (focused) 2.dp else 1.dp, if (checked) colors.primary else colors.outline, shape)) {
            if (checked) Canvas(Modifier.fillMaxSize()) {
                drawLine(colors.onPrimary, Offset(size.width * .24f, size.height * .51f), Offset(size.width * .43f, size.height * .70f), 2.dp.toPx(), StrokeCap.Round)
                drawLine(colors.onPrimary, Offset(size.width * .43f, size.height * .70f), Offset(size.width * .77f, size.height * .31f), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

@Composable
fun FmChoiceChip(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, multiSelect: Boolean = false, label: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(9.dp)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val action = if (multiSelect) Modifier.toggleable(selected, interaction, null, enabled, Role.Checkbox) { onClick() }
        else Modifier.selectable(selected, interaction, null, enabled, Role.RadioButton, onClick)
    Box(modifier.sizeIn(minWidth = FmTokens.TouchTarget, minHeight = FmTokens.TouchTarget).clip(shape).background(if (selected) colors.primary.copy(alpha = .12f) else Color.Transparent)
        .border(if (focused) 2.dp else 1.dp, if (selected || focused) colors.primary else colors.outlineVariant, shape)
        .then(action).padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides (if (selected) colors.primary else colors.onSurfaceVariant).copy(alpha = if (enabled) 1f else .38f)) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { label() }
        }
    }
}

/** Filled selection only: no underline or Material indicator pill. */
@Composable
fun FmSegments(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.selectableGroup().clip(RoundedCornerShape(10.dp)).background(colors.surfaceVariant.copy(alpha = .5f)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { index, title ->
            val active = index == selected
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            val shape = RoundedCornerShape(7.dp)
            Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(shape).background(if (active) colors.surface else Color.Transparent)
                .then(if (focused) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                .selectable(active, interaction, null, role = Role.Tab) { onSelect(index) }.padding(horizontal = 10.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = if (active) colors.primary else colors.onSurfaceVariant)
            }
        }
    }
}
