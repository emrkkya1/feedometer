package app.feedometer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.feedometer.R
import app.feedometer.core.model.Feature
import app.feedometer.core.rules.*
import app.feedometer.data.*
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import app.feedometer.ui.components.FmIconButton as IconButton
import app.feedometer.ui.components.FmTextButton as TextButton
import app.feedometer.ui.components.FmSwitch as Switch
import app.feedometer.ui.components.FmPopover as DropdownMenu
import app.feedometer.ui.components.FmMenuItem as DropdownMenuItem
import app.feedometer.ui.components.FmSelectionBox as OutlinedCard
import app.feedometer.ui.components.FmChoiceChip as FilterChip
import app.feedometer.ui.components.FmTextField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleEditor(apps: List<InstalledApp>, existing: RuleEntity?, initialPackage: String?, dismiss: () -> Unit, save: (RuleEntity, () -> Unit) -> Unit) {
    val context = LocalContext.current
    val original = remember(existing?.id) { existing?.let { runCatching { it.domain() }.getOrNull() } }
    val draftId = rememberSaveable { existing?.id ?: UUID.randomUUID().toString() }
    var pkg by rememberSaveable { mutableStateOf(existing?.packageName ?: initialPackage.orEmpty()) }
    var featureName by rememberSaveable { mutableStateOf(existing?.feature) }
    val feature = featureName?.let(Feature::valueOf)
    var modeName by rememberSaveable { mutableStateOf(original?.mode?.name ?: Mode.DAILY_TIME.name) }
    val mode = Mode.valueOf(modeName)
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(original?.let {
        when (it.mode) {
            Mode.DAILY_TIME, Mode.HOURLY_TIME, Mode.SESSION_TIME -> (it.limit / 60_000).toString()
            Mode.OPEN_DELAY -> (it.limit / 1000).toString()
            else -> it.limit.toString()
        }
    } ?: "30") }
    var scheduled by rememberSaveable { mutableStateOf(original?.schedules?.isNotEmpty() == true) }
    var start by rememberSaveable { mutableStateOf(original?.schedules?.firstOrNull()?.start?.toString() ?: "09:00") }
    var end by rememberSaveable { mutableStateOf(original?.schedules?.firstOrNull()?.end?.toString() ?: "17:00") }
    var dayMask by rememberSaveable { mutableIntStateOf(original?.schedules?.firstOrNull()?.days?.fold(0) { a, day -> a or (1 shl (day.value - 1)) } ?: 127) }
    var appPicker by rememberSaveable { mutableStateOf(false) }
    var invalid by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val timed = mode in setOf(Mode.DAILY_TIME, Mode.HOURLY_TIME, Mode.SESSION_TIME, Mode.OPEN_DELAY)
    val counted = mode in setOf(Mode.DAILY_OPENS, Mode.DAILY_ITEMS, Mode.SESSION_ITEMS)
    val allowed = featuresFor(pkg)

    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Scaffold(modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding(), topBar = {
                TopAppBar(title = { Text(stringResource(if (existing == null) R.string.create_rule else R.string.edit_rule)) },
                    navigationIcon = { IconButton(onClick = dismiss) { Icon(painterResource(UiIcons.Close), stringResource(R.string.close)) } },
                    actions = { TextButton(enabled = !saving, onClick = {
                        val record = runCatching {
                            require(pkg.isNotBlank())
                            require(feature in allowed)
                            require(mode in modesFor(feature))
                            val numeric = if (timed || counted) amount.toLong().also { require(it in 0..100_000) } else 0
                            val limit = when (mode) {
                                Mode.DAILY_TIME, Mode.HOURLY_TIME, Mode.SESSION_TIME -> numeric * 60_000
                                Mode.OPEN_DELAY -> numeric * 1000
                                else -> numeric
                            }
                            val schedules = if (scheduled) listOf(Schedule(DayOfWeek.entries.filter { dayMask and (1 shl (it.value - 1)) != 0 }.toSet(), LocalTime.parse(start), LocalTime.parse(end))) else emptyList()
                            val rule = Rule(draftId, Scope(pkg, feature), mode, limit, existing?.enabled ?: true, schedules)
                            val appLabel = apps.find { it.packageName == pkg }?.label ?: pkg
                            RuleEntity.from(rule, title.trim().take(80).ifEmpty { "$appLabel · ${context.getString(feature.label())}" })
                                .copy(pauseBoot = existing?.pauseBoot.orEmpty(), pauseUntil = existing?.pauseUntil ?: 0)
                        }.getOrNull()
                        if (record == null) invalid = true else {
                            saving = true; saveFailed = false
                            save(record) { saving = false; saveFailed = true }
                        }
                    }) { Text(stringResource(R.string.save)) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
            }) { padding ->
                Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    ChoiceField(stringResource(R.string.choose_app), apps.find { it.packageName == pkg }?.label ?: pkg.ifEmpty { context.getString(R.string.choose) }, pkg.takeIf { it.isNotEmpty() }) { appPicker = true }
                    DropdownChoice(stringResource(R.string.target), feature, allowed, { context.getString(it.label()) }) {
                        featureName = it?.name
                        if (mode !in modesFor(it)) modeName = Mode.BLOCK.name
                    }
                    DropdownChoice(stringResource(R.string.mode), mode, modesFor(feature), { context.getString(it.label()) }) { modeName = it.name }
                    if (timed || counted) FmTextField(amount, { amount = it.filter(Char::isDigit).take(6); invalid = false },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = stringResource(if (counted) R.string.limit_count else if (mode == Mode.OPEN_DELAY) R.string.limit_seconds else R.string.limit_minutes),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    if (mode == Mode.DM_ONLY) InfoCard(stringResource(R.string.dm_only), stringResource(R.string.dm_help))
                    if (mode == Mode.SINGLE_REEL) InfoCard(stringResource(R.string.single_reel), stringResource(R.string.single_help))
                    FmTextField(title, { title = it.take(80) }, modifier = Modifier.fillMaxWidth(), label = stringResource(R.string.rule_name))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SectionTitle(stringResource(R.string.schedule))
                            Text(stringResource(if (scheduled) R.string.scheduled else R.string.always), style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(scheduled, { scheduled = it })
                    }
                    if (scheduled) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DayOfWeek.entries.forEach { day ->
                                FilterChip(selected = dayMask and (1 shl (day.value - 1)) != 0,
                                    onClick = { dayMask = dayMask xor (1 shl (day.value - 1)) },
                                    multiSelect = true,
                                    label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FmTextField(start, { start = it.take(5) }, label = stringResource(R.string.start_time), modifier = Modifier.weight(1f))
                            FmTextField(end, { end = it.take(5) }, label = stringResource(R.string.end_time), modifier = Modifier.weight(1f))
                        }
                        Text(stringResource(R.string.schedule_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (feature != null) InfoCard(stringResource(R.string.experimental), stringResource(R.string.experimental_body))
                    if (feature in setOf(Feature.HOME_FEED, Feature.REELS_TAB)) Text(stringResource(R.string.partial_overlay_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.limited_features), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (invalid) Text(stringResource(R.string.form_invalid), color = MaterialTheme.colorScheme.error)
                    if (saveFailed) Text(stringResource(R.string.operation_failed), color = MaterialTheme.colorScheme.error)
                    if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
    if (appPicker) AppPicker(apps, dismiss = { appPicker = false }) { app ->
        pkg = app.packageName
        featureName = null
        if (mode !in modesFor(null)) modeName = Mode.DAILY_TIME.name
        appPicker = false
    }
}

@Composable
private fun ChoiceField(label: String, value: String, packageName: String? = null, click: () -> Unit) {
    OutlinedCard(onClick = click, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (packageName != null) InstalledAppIcon(packageName, modifier = Modifier.padding(end = 14.dp), size = 36.dp)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
            Icon(painterResource(UiIcons.ChevronDown), null)
        }
    }
}

@Composable
private fun <T> DropdownChoice(label: String, selected: T, values: List<T>, name: (T) -> String, choose: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ChoiceField(label, name(selected)) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            values.forEach { value -> DropdownMenuItem(text = { Text(name(value)) }, selected = value == selected, onClick = { choose(value); open = false }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPicker(apps: List<InstalledApp>, dismiss: () -> Unit, choose: (InstalledApp) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.choose_app), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = dismiss) { Icon(painterResource(UiIcons.Close), stringResource(R.string.close)) }
                }
                FmTextField(search, { search = it }, label = stringResource(R.string.search_apps), modifier = Modifier.fillMaxWidth())
                val matching = apps.filter { it.label.contains(search, true) || it.packageName.contains(search, true) }
                if (matching.isEmpty()) Text(stringResource(R.string.no_apps))
                LazyColumn {
                    items(matching, key = { it.packageName }) { app ->
                        Row(Modifier.fillMaxWidth().clickable { choose(app) }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            InstalledAppIcon(app.packageName, modifier = Modifier.padding(end = 14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.titleMedium)
                                Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
