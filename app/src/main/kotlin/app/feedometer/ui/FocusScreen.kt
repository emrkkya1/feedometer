package app.feedometer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.feedometer.R
import app.feedometer.data.*
import app.feedometer.ui.components.FmButton as Button
import app.feedometer.ui.components.FmSecondaryButton as OutlinedButton
import app.feedometer.ui.components.FmCheckbox as Checkbox
import app.feedometer.ui.components.FmTextField

@Composable
fun FocusScreen(modifier: Modifier, apps: List<InstalledApp>, settings: AppSettings, connected: Boolean, elapsed: Long, boot: String, start: (Set<String>, Int) -> Unit, end: () -> Unit, controlsLocked: Boolean = false) {
    var minutes by rememberSaveable { mutableStateOf("25") }
    var selected by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var search by rememberSaveable { mutableStateOf("") }
    val running = settings.focus(boot, elapsed)
    LazyColumn(modifier, contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { Text(stringResource(R.string.focus_heading), style = MaterialTheme.typography.headlineLarge) }
        if (controlsLocked) item { Text(stringResource(R.string.strict_change_locked), style = MaterialTheme.typography.labelMedium) }
        if (running != null) {
            item {
                val seconds = ((running.untilElapsedMillis - elapsed).coerceAtLeast(0) + 999) / 1000
                Text("%02d:%02d".format(seconds / 60, seconds % 60), fontSize = 52.sp, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(if (connected) R.string.focus_running else R.string.focus_interrupted), style = MaterialTheme.typography.bodyLarge)
            }
            item { OutlinedButton(onClick = end, enabled = !controlsLocked, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.end_focus)) } }
            items(apps.filter { it.packageName in running.packages }, key = { it.packageName }) { app ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    InstalledAppIcon(app.packageName, size = 36.dp)
                    Text(app.label, style = MaterialTheme.typography.titleMedium)
                }
            }
        } else {
            item { Text(stringResource(R.string.focus_body), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { FmTextField(minutes, { minutes = it.filter(Char::isDigit).take(3) }, label = stringResource(R.string.focus_duration), modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) }
            item {
                Button(onClick = { start(selected.toSet(), minutes.toInt()) }, enabled = !controlsLocked && connected && selected.isNotEmpty() && (minutes.toIntOrNull() ?: 0) in 1..480, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text(stringResource(R.string.start_focus)) }
                if (!connected) Text(stringResource(R.string.focus_need_service), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp))
            }
            item { SectionTitle(stringResource(R.string.focus_apps)); Text(pluralStringResource(R.plurals.selected_apps, selected.size, selected.size), style = MaterialTheme.typography.bodySmall) }
            item { FmTextField(search, { search = it }, label = stringResource(R.string.search_apps), modifier = Modifier.fillMaxWidth()) }
            items(apps.filter { it.label.contains(search, true) }, key = { it.packageName }) { app ->
                val checked = app.packageName in selected
                val toggle = { selected = if (checked) selected - app.packageName else selected + app.packageName }
                Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = { toggle() }).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked, null)
                    InstalledAppIcon(app.packageName, modifier = Modifier.padding(start = 8.dp), size = 36.dp)
                    Text(app.label, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
