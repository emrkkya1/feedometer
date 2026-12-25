package app.feedometer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.feedometer.R
import app.feedometer.core.strict.*
import app.feedometer.ui.components.*

internal fun StrictDuration.label() = when (this) {
    StrictDuration.TIMED -> R.string.strict_timed
    StrictDuration.UNTIL_UNLOCKED -> R.string.strict_until_unlocked
    StrictDuration.SCHEDULES -> R.string.strict_schedules
}
internal fun StrictUnlock.label() = when (this) {
    StrictUnlock.NONE -> R.string.strict_automatic
    StrictUnlock.COOLDOWN -> R.string.strict_cooldown
    StrictUnlock.PIN -> R.string.strict_pin
    StrictUnlock.CHARGER -> R.string.strict_charger
}
internal fun LockedAction.label() = when (this) {
    LockedAction.EDIT_RULES -> R.string.strict_lock_edits
    LockedAction.TOGGLE_PAUSE -> R.string.strict_lock_toggles
    LockedAction.END_FOCUS -> R.string.strict_lock_focus
    LockedAction.ERASE_HISTORY -> R.string.strict_lock_history
}

/** Setup is a draft until the second explicit confirmation; PIN never enters saved state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StrictModeScreen(state: StrictState, elapsed: Long, boot: String, schedulesActive: Boolean, connected: Boolean,
    dismiss: () -> Unit, activate: (StrictDuration, StrictUnlock, Int, Int, Set<LockedAction>, String) -> Unit,
    beginUnlock: (Boolean) -> Unit, unlock: (String, Boolean) -> Unit) {
    var duration by remember { mutableStateOf(StrictDuration.TIMED) }
    var method by remember { mutableStateOf(StrictUnlock.NONE) }
    var minutes by remember { mutableStateOf("60") }
    var cooldown by remember { mutableStateOf("5") }
    var actions by remember { mutableStateOf(LockedAction.entries.toSet()) }
    var pin by remember { mutableStateOf("") }
    var pinAgain by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf(false) }
    var emergencyConfirmation by remember { mutableStateOf(false) }
    val locked = state.locked(elapsed, boot, schedulesActive)
    val emergency = state.emergency
    val valid = state.loaded && connected && actions.isNotEmpty() && (duration != StrictDuration.TIMED || (minutes.toIntOrNull() ?: 0) in 1..10080) &&
        (method != StrictUnlock.COOLDOWN || (cooldown.toIntOrNull() ?: 0) in 1..1440) && (duration != StrictDuration.SCHEDULES || schedulesActive) &&
        (duration != StrictDuration.UNTIL_UNLOCKED || method != StrictUnlock.NONE) &&
        (method != StrictUnlock.PIN || (pin.matches(Regex("[0-9]{4,12}")) && pin == pinAgain))
    LaunchedEffect(state.enabled) { pin = ""; pinAgain = ""; confirmation = false }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Scaffold(Modifier.fillMaxSize().systemBarsPadding().imePadding(), topBar = {
                TopAppBar(title = { Text(stringResource(R.string.strict_mode)) }, navigationIcon = {
                    FmTextButton(onClick = dismiss) { Text(stringResource(R.string.close)) }
                })
            }) { padding ->
                Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.strict_limits), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!state.loaded) Text(stringResource(R.string.strict_loading))
                    else if (locked) {
                        Text(stringResource(R.string.strict_active), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(state.duration.label()) + " · " + stringResource(state.unlock.label()))
                        if (state.duration == StrictDuration.TIMED) Text(stringResource(R.string.strict_remaining, seconds(state.timer.left(elapsed, boot))))
                        if (state.duration == StrictDuration.SCHEDULES) Text(stringResource(if (schedulesActive) R.string.strict_schedule_running else R.string.strict_schedule_finished))
                        state.actions.forEach { Text("• " + stringResource(it.label()), style = MaterialTheme.typography.bodyMedium) }
                        if (state.unlock == StrictUnlock.PIN) {
                            PinField(pin, { pin = it }, stringResource(R.string.strict_enter_pin))
                            state.pinRetry?.left(elapsed, boot)?.takeIf { it > 0 }?.let { Text(stringResource(R.string.strict_remaining, seconds(it))) }
                        }
                        if (state.unlock == StrictUnlock.CHARGER) Text(stringResource(R.string.strict_charger_hint))
                        if (state.unlock == StrictUnlock.COOLDOWN && state.cooldown == null) FmSecondaryButton(onClick = { beginUnlock(false) }) { Text(stringResource(R.string.strict_begin_cooldown)) }
                        state.cooldown?.let { Text(stringResource(R.string.strict_remaining, seconds(it.left(elapsed, boot)))) }
                        FmButton(onClick = { unlock(pin, false); pin = "" }, enabled = state.durationReady(elapsed, boot, schedulesActive) &&
                            (state.unlock != StrictUnlock.COOLDOWN || state.cooldown?.left(elapsed, boot) == 0L)) { Text(stringResource(R.string.strict_unlock)) }
                        HorizontalDivider()
                        Text(stringResource(R.string.strict_emergency_hint), style = MaterialTheme.typography.bodySmall)
                        if (emergency == null) FmTextButton(onClick = { emergencyConfirmation = true }) { Text(stringResource(R.string.strict_emergency)) }
                        else {
                            Text(stringResource(R.string.strict_remaining, seconds(emergency.left(elapsed, boot))))
                            FmSecondaryButton(onClick = { unlock("", true) }, enabled = emergency.left(elapsed, boot) == 0L) { Text(stringResource(R.string.strict_finish_emergency)) }
                        }
                    } else {
                        Text(stringResource(R.string.strict_duration), style = MaterialTheme.typography.titleMedium)
                        StrictDuration.entries.forEach { option -> FmChoiceChip(option == duration, {
                            duration = option; if (option == StrictDuration.UNTIL_UNLOCKED && method == StrictUnlock.NONE) method = StrictUnlock.COOLDOWN
                        }, Modifier.fillMaxWidth(), label = { Text(stringResource(option.label())) }) }
                        if (duration == StrictDuration.TIMED) FmTextField(minutes, { minutes = it.filter(Char::isDigit).take(5) }, stringResource(R.string.strict_minutes), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        if (duration == StrictDuration.SCHEDULES) Text(stringResource(R.string.strict_schedule_hint), style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(R.string.strict_unlock_method), style = MaterialTheme.typography.titleMedium)
                        StrictUnlock.entries.filter { duration != StrictDuration.UNTIL_UNLOCKED || it != StrictUnlock.NONE }.forEach { option ->
                            FmChoiceChip(option == method, { method = option }, Modifier.fillMaxWidth(), label = { Text(stringResource(option.label())) })
                        }
                        Text(stringResource(R.string.strict_combination_hint), style = MaterialTheme.typography.bodySmall)
                        if (method == StrictUnlock.COOLDOWN) FmTextField(cooldown, { cooldown = it.filter(Char::isDigit).take(4) }, stringResource(R.string.strict_cooldown_minutes), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        if (method == StrictUnlock.PIN) {
                            PinField(pin, { pin = it }, stringResource(R.string.strict_pin))
                            PinField(pinAgain, { pinAgain = it }, stringResource(R.string.strict_confirm_pin))
                        }
                        Text(stringResource(R.string.strict_options), style = MaterialTheme.typography.titleMedium)
                        LockedAction.entries.forEach { option -> FmChoiceChip(option in actions, {
                            actions = if (option in actions) actions - option else actions + option
                        }, Modifier.fillMaxWidth(), multiSelect = true, label = { Text(stringResource(option.label())) }) }
                        if (!connected) Text(stringResource(R.string.strict_need_service), color = MaterialTheme.colorScheme.error)
                        FmButton(onClick = { confirmation = true }, enabled = valid) { Text(stringResource(R.string.strict_activate)) }
                    }
                }
            }
        }
    }
    if (confirmation) AlertDialog(onDismissRequest = { confirmation = false }, title = { Text(stringResource(R.string.strict_confirm_title)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(duration.label()) + " · " + stringResource(method.label()))
            if (duration == StrictDuration.TIMED) Text(stringResource(R.string.strict_minutes) + ": " + minutes)
            actions.forEach { Text("• " + stringResource(it.label())) }
            Text(stringResource(R.string.strict_confirm_body))
        } }, confirmButton = { FmTextButton(onClick = {
            if (valid) activate(duration, method, if (duration == StrictDuration.TIMED) minutes.toInt() else 60,
                if (method == StrictUnlock.COOLDOWN) cooldown.toInt() else 5, actions, pin)
            confirmation = false; pin = ""; pinAgain = ""
        }, enabled = valid) { Text(stringResource(R.string.strict_activate)) } }, dismissButton = { FmTextButton(onClick = { confirmation = false }) { Text(stringResource(R.string.cancel)) } })
    if (emergencyConfirmation) AlertDialog(onDismissRequest = { emergencyConfirmation = false }, title = { Text(stringResource(R.string.strict_emergency)) },
        text = { Text(stringResource(R.string.strict_emergency_hint)) }, confirmButton = { FmTextButton(onClick = { beginUnlock(true); emergencyConfirmation = false }) { Text(stringResource(R.string.strict_begin_wait)) } },
        dismissButton = { FmTextButton(onClick = { emergencyConfirmation = false }) { Text(stringResource(R.string.cancel)) } })
}

private fun seconds(ms: Long): String { val s = (ms + 999) / 1000; return "%d:%02d".format(s / 60, s % 60) }
@Composable
private fun PinField(value: String, change: (String) -> Unit, label: String) {
    FmTextField(value, { change(it.filter(Char::isDigit).take(12)) }, label,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), visualTransformation = PasswordVisualTransformation())
}
