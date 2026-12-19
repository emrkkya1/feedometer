package app.feedometer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.feedometer.R
import app.feedometer.ui.components.FmButton as Button
import app.feedometer.ui.components.FmSecondaryButton as OutlinedButton
import app.feedometer.ui.components.FmTextButton as TextButton

@Composable
fun SettingsScreen(modifier: Modifier, setup: () -> Unit, erase: () -> Unit) {
    var confirmErase by remember { mutableStateOf(false) }
    var noticesOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LazyColumn(modifier, contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            InfoCard(stringResource(R.string.accessibility), stringResource(R.string.setup_hint))
            Spacer(Modifier.height(12.dp))
            Button(onClick = setup, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.open_accessibility)) }
        }
        item { Text(stringResource(R.string.sideload_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { InfoCard(stringResource(R.string.privacy), stringResource(R.string.privacy_body)) }
        item { InfoCard(stringResource(R.string.compatibility), stringResource(R.string.compatibility_body)) }
        item { Text(stringResource(R.string.following_limit), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { InfoCard(stringResource(R.string.history), stringResource(R.string.history_body)) }
        item { OutlinedButton(onClick = { confirmErase = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.erase_history)) } }
        item { TextButton(onClick = { noticesOpen = true }) { Text(stringResource(R.string.open_source_notices)) } }
        item { Text(stringResource(R.string.version, stringResource(R.string.app_version)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (confirmErase) AlertDialog(onDismissRequest = { confirmErase = false }, title = { Text(stringResource(R.string.erase_title)) }, text = { Text(stringResource(R.string.erase_body)) },
        confirmButton = { TextButton(onClick = { erase(); confirmErase = false }) { Text(stringResource(R.string.erase_history)) } },
        dismissButton = { TextButton(onClick = { confirmErase = false }) { Text(stringResource(R.string.cancel)) } })
    if (noticesOpen) {
        val notices by produceState("") {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                listOf("THIRD_PARTY_NOTICES.txt", "licenses/Syne-OFL.txt", "licenses/Lucide.txt", "licenses/Doodle.txt").joinToString("\n\n") { file ->
                    context.assets.open(file).bufferedReader().use { it.readText() }
                }
            }
        }
        AlertDialog(onDismissRequest = { noticesOpen = false }, title = { Text(stringResource(R.string.open_source_notices)) },
            text = { SelectionContainer { Text(notices, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState())) } },
            confirmButton = { TextButton(onClick = { noticesOpen = false }) { Text(stringResource(R.string.close)) } })
    }
}
