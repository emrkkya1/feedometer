package app.feedometer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import app.feedometer.R
import app.feedometer.updates.UpdateState
import app.feedometer.ui.components.*

@Composable
internal fun SettingsScreen(modifier: Modifier, setup: () -> Unit, erase: () -> Unit,
    automaticUpdates: Boolean = true, changeAutomaticUpdates: (Boolean) -> Unit = {}, update: UpdateState = UpdateState(),
    checkUpdates: () -> Unit = {}, connected: Boolean = false, openUpdate: () -> Unit = {}, openStrict: () -> Unit = {}, strictActive: Boolean = false, historyLocked: Boolean = false) {
    var detail by remember { mutableStateOf<Int?>(null) }
    var confirmErase by remember { mutableStateOf(false) }
    var noticesOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LazyColumn(modifier, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { SettingsSection(stringResource(R.string.protection_section)) {
            SettingsRow(stringResource(R.string.accessibility), stringResource(if (connected) R.string.protection_connected else R.string.protection_stopped), setup)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsRow(stringResource(R.string.strict_mode), stringResource(if (strictActive) R.string.strict_active else R.string.strict_setup), openStrict)
        } }
        item { SettingsSection(stringResource(R.string.updates_section)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(R.string.automatic_updates), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.automatic_updates_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FmSwitch(automaticUpdates, changeAutomaticUpdates, Modifier.semanticsLabel(context.getString(R.string.automatic_updates)))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsRow(stringResource(R.string.check_updates), stringResource(if (update.checking) R.string.update_checking else update.message ?: R.string.update_source), checkUpdates)
            update.release?.let { release ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(stringResource(R.string.update_available, release.version.toString()), null, openUpdate)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsRow(stringResource(R.string.installed_version), stringResource(R.string.app_version))
        } }
        item { SettingsSection(stringResource(R.string.data_section)) {
            SettingsRow(stringResource(R.string.privacy), stringResource(R.string.on_device), { detail = R.string.privacy_body_v2 })
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsRow(stringResource(R.string.erase_history), if (historyLocked) stringResource(R.string.strict_change_locked) else null, { confirmErase = true }, destructive = true, enabled = !historyLocked)
        } }
        item { SettingsSection(stringResource(R.string.about_section)) {
            SettingsRow(stringResource(R.string.compatibility), null, { detail = R.string.compatibility_body_v2 })
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsRow(stringResource(R.string.open_source_notices), null, { noticesOpen = true })
        } }
    }
    detail?.let { body -> AlertDialog(onDismissRequest = { detail = null }, text = { Text(stringResource(body)) },
        confirmButton = { FmTextButton(onClick = { detail = null }) { Text(stringResource(R.string.close)) } }) }
    if (confirmErase) AlertDialog(onDismissRequest = { confirmErase = false }, title = { Text(stringResource(R.string.erase_title)) }, text = { Text(stringResource(R.string.erase_body)) },
        confirmButton = { FmTextButton(onClick = { erase(); confirmErase = false }) { Text(stringResource(R.string.erase_history)) } },
        dismissButton = { FmTextButton(onClick = { confirmErase = false }) { Text(stringResource(R.string.cancel)) } })
    if (noticesOpen) {
        val notices by produceState("") { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            listOf("THIRD_PARTY_NOTICES.txt", "licenses/Syne-OFL.txt", "licenses/Lucide.txt", "licenses/Doodle.txt").joinToString("\n\n") { context.assets.open(it).bufferedReader().use { reader -> reader.readText() } }
        } }
        AlertDialog(onDismissRequest = { noticesOpen = false }, title = { Text(stringResource(R.string.open_source_notices)) },
            text = { SelectionContainer { Text(notices, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState())) } },
            confirmButton = { FmTextButton(onClick = { noticesOpen = false }) { Text(stringResource(R.string.close)) } })
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) { Column(content = content) }
    }
}

@Composable
private fun SettingsRow(title: String, subtitle: String? = null, action: (() -> Unit)? = null, destructive: Boolean = false, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).then(if (action != null) Modifier.clickable(enabled = enabled, onClick = action) else Modifier)
        .padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (action != null) Icon(painterResource(UiIcons.ChevronDown), null, Modifier.size(18.dp))
    }
}

private fun Modifier.semanticsLabel(label: String) = this.then(Modifier.semantics { contentDescription = label })
