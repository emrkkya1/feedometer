package app.feedometer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.feedometer.R
import app.feedometer.core.rules.*
import app.feedometer.data.*
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import app.feedometer.ui.components.FmIconButton as IconButton
import app.feedometer.ui.components.FmTonalIconButton as FilledTonalIconButton
import app.feedometer.ui.components.FmTextButton as TextButton
import app.feedometer.ui.components.FmSwitch as Switch
import app.feedometer.ui.components.FmPopover as DropdownMenu
import app.feedometer.ui.components.FmTextField
import app.feedometer.ui.components.FmSelectionBox
import app.feedometer.ui.components.FmChoiceChip as FilterChip

// Only primitive JSON strings enter SavedState; no reflection/serialized Kotlin class names.
private val LimitsSaver = listSaver<List<RuleEntity>, String>(save = { list -> list.map { r ->
    JSONObject().put("id", r.id).put("title", r.title).put("pkg", r.packageName).put("feature", r.feature ?: JSONObject.NULL)
        .put("mode", r.mode).put("limit", r.limit).put("enabled", r.enabled).put("schedules", r.schedules)
        .put("boot", r.pauseBoot).put("until", r.pauseUntil).put("group", r.groupId).put("entry", r.entryId)
        .put("position", r.position).put("dm", r.exemptDm).toString()
} }, restore = { list -> list.map { text -> val j = JSONObject(text)
    RuleEntity(j.getString("id"), j.getString("title"), j.getString("pkg"), if (j.isNull("feature")) null else j.getString("feature"),
        j.getString("mode"), j.getLong("limit"), j.getBoolean("enabled"), j.getString("schedules"), j.getString("boot"), j.getLong("until"),
        j.getString("group"), j.getString("entry"), j.getInt("position"), j.getBoolean("dm"))
} })

internal fun List<RuleEntity>.entries() = sortedWith(compareBy<RuleEntity> { it.position }.thenBy { it.id })
    .groupBy { it.entryId.ifEmpty { it.id } }.toList()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GroupEditor(apps: List<InstalledApp>, existing: RuleGroupWithLimits?, initialPackage: String?, dismiss: () -> Unit,
    save: (RuleGroupEntity, List<RuleEntity>, () -> Unit) -> Unit) {
    val context = LocalContext.current
    val old = existing?.group
    val oldSchedule = remember(old?.id) { old?.let { ScheduleCodec.decode(it.schedules) }.orEmpty() }
    var id by rememberSaveable { mutableStateOf(old?.id ?: UUID.randomUUID().toString()) }
    var name by rememberSaveable { mutableStateOf(old?.title.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(old?.iconKey ?: "target") }
    var limits by rememberSaveable(stateSaver = LimitsSaver) { mutableStateOf(existing?.limits.orEmpty()) }
    var scheduled by rememberSaveable { mutableStateOf(oldSchedule.isNotEmpty()) }
    var scheduleTouched by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableStateOf(oldSchedule.firstOrNull()?.start?.toString() ?: "09:00") }
    var end by rememberSaveable { mutableStateOf(oldSchedule.firstOrNull()?.end?.toString() ?: "17:00") }
    var days by rememberSaveable { mutableIntStateOf(oldSchedule.firstOrNull()?.days?.fold(0) { a, d -> a or (1 shl (d.value - 1)) } ?: 127) }
    var iconsOpen by remember { mutableStateOf(false) }
    var limitOpen by rememberSaveable { mutableStateOf(false) }
    var websiteOpen by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val entries = limits.entries()
    Dialog(onDismissRequest = { if (!saving) dismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Scaffold(Modifier.fillMaxSize().systemBarsPadding().imePadding(), topBar = {
                TopAppBar(title = { Text(stringResource(if (old == null) R.string.create_rule else R.string.edit_rule)) },
                    navigationIcon = { IconButton(onClick = dismiss, enabled = !saving) { Icon(painterResource(UiIcons.Close), stringResource(R.string.close)) } },
                    actions = { TextButton(enabled = !saving && name.isNotBlank() && limits.isNotEmpty(), onClick = {
                        val result = runCatching {
                            val schedule = if (!scheduleTouched && old != null) old.schedules else ScheduleCodec.encode(
                                if (!scheduled) emptyList() else listOf(Schedule(DayOfWeek.entries.filter { days and (1 shl (it.value - 1)) != 0 }.toSet(), LocalTime.parse(start), LocalTime.parse(end))))
                            RuleGroupEntity(id, name.trim().take(80), icon, old?.enabled ?: true, schedule, old?.pauseBoot.orEmpty(), old?.pauseUntil ?: 0)
                        }.getOrNull()
                        if (result == null) error = true else {
                            error = false; saving = true
                            save(result, limits) { saving = false; error = true }
                        }
                    }) { Text(stringResource(R.string.save)) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
            }) { padding ->
                Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box {
                            FilledTonalIconButton(onClick = { iconsOpen = true }, modifier = Modifier.size(64.dp)) {
                                RuleIcon(icon, Modifier.size(42.dp), stringResource(R.string.choose_icon))
                            }
                            DropdownMenu(iconsOpen, { iconsOpen = false }) {
                                RuleIcons.keys.toList().chunked(5).forEach { row ->
                                    Row { row.forEach { key -> IconButton(onClick = { icon = key; iconsOpen = false }) { RuleIcon(key, Modifier.size(32.dp), key) } } }
                                }
                            }
                        }
                        FmTextField(name, { name = it.take(80) }, label = stringResource(R.string.rule_name), modifier = Modifier.weight(1f))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.limits), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { editing = null; limitOpen = true }) { Icon(painterResource(UiIcons.Add), stringResource(R.string.add_limit)) }
                        }
                         if (entries.isEmpty()) TextButton(onClick = { editing = null; limitOpen = true }) { Text(stringResource(R.string.add_limit)) }
                         TextButton(onClick = { editing = null; websiteOpen = true }) { Text(stringResource(R.string.add_website)) }
                        entries.forEach { (entryId, rows) ->
                            val website = rows.first().packageName.startsWith(Websites.PREFIX)
                            Row(Modifier.fillMaxWidth().clickable { editing = entryId; if (website) websiteOpen = true else limitOpen = true }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (website) Icon(painterResource(UiIcons.Rules), null, Modifier.size(36.dp)) else InstalledAppIcon(rows.first().packageName, size = 36.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(if (website) Websites.domain(rows.first().packageName) else apps.find { it.packageName == rows.first().packageName }?.label ?: rows.first().packageName, style = MaterialTheme.typography.titleMedium)
                                    Text(context.limitSummary(rows), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { limits = limits.filterNot { (it.entryId.ifEmpty { it.id }) == entryId } }) { Icon(painterResource(UiIcons.Close), stringResource(R.string.remove_limit)) }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.schedule), style = MaterialTheme.typography.titleLarge)
                                Text(stringResource(if (scheduled) R.string.scheduled else R.string.always), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(scheduled, { scheduled = it; scheduleTouched = true }, modifier = Modifier.semantics { contentDescription = context.getString(R.string.schedule) })
                        }
                        if (scheduled) {
                            if (oldSchedule.size > 1 && !scheduleTouched) Text(stringResource(R.string.existing_schedule_preserved), style = MaterialTheme.typography.bodySmall)
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val rowWidth = maxOf(maxWidth, 348.dp)
                                Row(Modifier.horizontalScroll(rememberScrollState()).width(rowWidth), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    DayOfWeek.entries.forEach { day ->
                                        FilterChip(days and (1 shl (day.value - 1)) != 0, { days = days xor (1 shl (day.value - 1)); scheduleTouched = true },
                                            modifier = Modifier.weight(1f).semantics { contentDescription = day.getDisplayName(TextStyle.FULL, Locale.getDefault()) },
                                            multiSelect = true, label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2), maxLines = 1) })
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TimeSelection(stringResource(R.string.start_time), start, Modifier.weight(1f)) { start = it; scheduleTouched = true }
                                TimeSelection(stringResource(R.string.end_time), end, Modifier.weight(1f)) { end = it; scheduleTouched = true }
                            }
                            if (start >= end) Text(stringResource(if (start == end) R.string.schedule_all_day else R.string.schedule_overnight), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (days == 0) Text(stringResource(R.string.choose_day), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (error) Text(stringResource(R.string.form_invalid), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (limitOpen) {
        val rows = entries.find { it.first == editing }?.second.orEmpty()
        val legacy = rows.any { !isSimpleLimit(it) }
        val accept: (List<RuleEntity>) -> Unit = { newRows ->
            val position = rows.firstOrNull()?.position ?: ((limits.maxOfOrNull { it.position } ?: -1) + 1)
            limits = limits.filterNot { editing != null && it.entryId.ifEmpty { it.id } == editing } + newRows.map { it.copy(position = position) }
            limitOpen = false
        }
        if (legacy) RuleEditor(apps, rows.first(), null, dismiss = { limitOpen = false }, save = { updated, _ ->
            accept(listOf(updated.copy(groupId = id, entryId = rows.first().entryId, exemptDm = rows.first().exemptDm)))
        }) else LimitEditor(apps, rows, if (limits.isEmpty()) initialPackage else null, groupId = id, dismiss = { limitOpen = false }, save = accept)
    }
    if (websiteOpen) WebsiteEditor(apps, entries.find { it.first == editing }?.second?.firstOrNull(), id, { websiteOpen = false }) { newRows ->
        val position = limits.maxOfOrNull { it.position }?.plus(1) ?: 0
        limits = limits.filterNot { editing != null && it.entryId.ifEmpty { it.id } == editing } + newRows.map { it.copy(position = position) }
        websiteOpen = false
    }
}

@Composable
private fun TimeSelection(label: String, value: String, modifier: Modifier, choose: (String) -> Unit) {
    val context = LocalContext.current
    FmSelectionBox(onClick = {
        val time = LocalTime.parse(value)
        android.app.TimePickerDialog(context, { _, hour, minute -> choose(String.format(Locale.ROOT, "%02d:%02d", hour, minute)) }, time.hour, time.minute, true).show()
    }, modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}
