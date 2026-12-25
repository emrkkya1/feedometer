package app.feedometer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.feedometer.R
import app.feedometer.core.model.*
import app.feedometer.core.rules.*
import app.feedometer.data.*
import java.util.UUID
import app.feedometer.ui.components.FmIconButton as IconButton
import app.feedometer.ui.components.FmTextButton as TextButton
import app.feedometer.ui.components.FmSwitch as Switch
import app.feedometer.ui.components.FmSecondaryButton as OutlinedButton
import app.feedometer.ui.components.FmSelectionBox as OutlinedCard
import app.feedometer.ui.components.FmTextField
import app.feedometer.ui.components.FmSegments

internal fun isSimpleLimit(r: RuleEntity): Boolean = when (r.feature?.let(Feature::valueOf)) {
    null -> r.mode in setOf(Mode.BLOCK.name, Mode.DAILY_TIME.name)
    Feature.HOME_FEED, Feature.REELS_TAB, Feature.EXPLORE -> r.packageName == Packages.INSTAGRAM && r.mode == Mode.BLOCK.name
    Feature.REEL_VIEWER -> r.packageName == Packages.INSTAGRAM && r.mode in setOf(Mode.BLOCK.name, Mode.DAILY_ITEMS.name, Mode.SESSION_ITEMS.name)
    Feature.SHORTS_TAB, Feature.SHORTS_PLAYER -> r.packageName == Packages.YOUTUBE && r.mode == Mode.BLOCK.name
    else -> false
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LimitEditor(apps: List<InstalledApp>, existing: List<RuleEntity>, initialPackage: String?, groupId: String,
    dismiss: () -> Unit, save: (List<RuleEntity>) -> Unit) {
    fun has(feature: Feature?, mode: Mode) = existing.any { it.feature == feature?.name && it.mode == mode.name }
    val countRule = existing.find { it.mode in setOf(Mode.DAILY_ITEMS.name, Mode.SESSION_ITEMS.name) }
    var entryId by rememberSaveable { mutableStateOf(existing.firstOrNull()?.entryId?.ifEmpty { existing.first().id } ?: UUID.randomUUID().toString()) }
    var pkg by rememberSaveable { mutableStateOf(existing.firstOrNull()?.packageName ?: initialPackage.orEmpty()) }
    var whole by rememberSaveable { mutableStateOf(has(null, Mode.BLOCK)) }
    var timed by rememberSaveable { mutableStateOf(if (existing.isEmpty()) true else has(null, Mode.DAILY_TIME)) }
    var minutes by rememberSaveable { mutableStateOf((existing.find { it.feature == null && it.mode == Mode.DAILY_TIME.name }?.limit?.div(60_000) ?: 30).toString()) }
    var feed by rememberSaveable { mutableStateOf(has(Feature.HOME_FEED, Mode.BLOCK)) }
    var explore by rememberSaveable { mutableStateOf(has(Feature.EXPLORE, Mode.BLOCK)) }
    var nav by rememberSaveable { mutableStateOf(has(Feature.REELS_TAB, Mode.BLOCK)) }
    var all by rememberSaveable { mutableStateOf(has(Feature.REEL_VIEWER, Mode.BLOCK)) }
    var counted by rememberSaveable { mutableStateOf(countRule != null) }
    var count by rememberSaveable { mutableStateOf((countRule?.limit ?: 5).toString()) }
    var daily by rememberSaveable { mutableStateOf(countRule?.mode == Mode.DAILY_ITEMS.name) }
    var dm by rememberSaveable { mutableStateOf(existing.any { it.exemptDm }) }
    var picker by rememberSaveable { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    val instagram = pkg == Packages.INSTAGRAM
    val youtube = pkg == Packages.YOUTUBE
    var shorts by rememberSaveable { mutableStateOf(has(Feature.SHORTS_PLAYER, Mode.BLOCK)) }
    var shortsNav by rememberSaveable { mutableStateOf(has(Feature.SHORTS_TAB, Mode.BLOCK)) }
    val valid = pkg.isNotEmpty() && (whole || (timed && (minutes.toLongOrNull() ?: 0) in 1..100_000) || (instagram && (feed || explore || nav || all || counted)) || (youtube && (shorts || shortsNav))) &&
        (whole || !timed || (minutes.toLongOrNull() ?: 0) in 1..100_000) &&
        (whole || !instagram || !counted || (count.toLongOrNull() ?: 0) in 1..100_000)

    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Scaffold(Modifier.fillMaxSize().systemBarsPadding().imePadding(), topBar = {
                TopAppBar(title = { Text(stringResource(R.string.add_limit)) }, navigationIcon = {
                    IconButton(onClick = dismiss) { Icon(painterResource(UiIcons.Back), stringResource(R.string.back)) }
                }, actions = { TextButton(enabled = valid, onClick = {
                    val rows = mutableListOf<RuleEntity>()
                    fun add(feature: Feature?, mode: Mode, amount: Long = 0, exemptDm: Boolean = false) {
                        val old = existing.find { it.feature == feature?.name && it.mode == mode.name }
                        val rule = Rule(old?.id ?: "$entryId:${feature?.name ?: "app"}:${mode.name}", Scope(pkg, feature), mode, amount, exemptDm = exemptDm)
                        rows += RuleEntity.from(rule, apps.find { it.packageName == pkg }?.label ?: pkg).copy(groupId = groupId, entryId = entryId)
                    }
                    if (whole) add(null, Mode.BLOCK) else {
                        if (timed) add(null, Mode.DAILY_TIME, minutes.toLong() * 60_000)
                        if (instagram) {
                            if (feed) add(Feature.HOME_FEED, Mode.BLOCK)
                            if (explore) add(Feature.EXPLORE, Mode.BLOCK)
                            if (nav) add(Feature.REELS_TAB, Mode.BLOCK)
                            if (all) add(Feature.REEL_VIEWER, Mode.BLOCK, exemptDm = dm)
                            if (counted) add(Feature.REEL_VIEWER, if (daily) Mode.DAILY_ITEMS else Mode.SESSION_ITEMS, count.toLong(), dm)
                        }
                        if (youtube) {
                            if (shorts) add(Feature.SHORTS_PLAYER, Mode.BLOCK)
                            if (shortsNav) add(Feature.SHORTS_TAB, Mode.BLOCK)
                        }
                    }
                    save(rows)
                }) { Text(stringResource(R.string.done)) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
            }) { padding ->
                Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    OutlinedCard(onClick = { picker = true }) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (pkg.isNotEmpty()) InstalledAppIcon(pkg)
                            Text(apps.find { it.packageName == pkg }?.label ?: stringResource(R.string.choose_app), modifier = Modifier.weight(1f))
                            Icon(painterResource(UiIcons.ChevronDown), null)
                        }
                    }
                    if (!instagram) SettingSwitch(stringResource(R.string.block_whole_app), whole, pkg.isNotEmpty()) { whole = it }
                    SettingSwitch(stringResource(R.string.daily_time), timed, pkg.isNotEmpty() && !whole) { timed = it }
                    if (timed && !whole) FmTextField(minutes, { minutes = it.filter(Char::isDigit).take(6) }, label = stringResource(R.string.limit_minutes), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    if (timed && !whole && (instagram && (feed || explore || nav || all || counted) || youtube && (shorts || shortsNav)))
                        Text(stringResource(R.string.allowance_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { advanced = true }, enabled = instagram || youtube, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Icon(painterResource(UiIcons.Rules), null); Spacer(Modifier.width(10.dp)); Text(stringResource(R.string.advanced_settings))
                    }
                }
            }
        }
    }
    if (picker) AppPicker(apps, dismiss = { picker = false }) { app ->
        if (pkg != app.packageName) { whole = false; feed = false; explore = false; nav = false; all = false; counted = false; dm = false; shorts = false; shortsNav = false }
        pkg = app.packageName; picker = false
    }
    if (advanced) ModalBottomSheet(onDismissRequest = { advanced = false }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.advanced_settings), style = MaterialTheme.typography.titleLarge)
            SettingSwitch(stringResource(R.string.block_whole_app), whole) { whole = it }
            if (youtube) {
                SettingSwitch(stringResource(R.string.block_shorts), shorts, !whole) { shorts = it }
                SettingSwitch(stringResource(R.string.block_shorts_nav), shortsNav, !whole) { shortsNav = it }
            }
            if (instagram) {
            SettingSwitch(stringResource(R.string.block_feed), feed, !whole) { feed = it }
            SettingSwitch(stringResource(R.string.block_explore), explore, !whole) { explore = it }
            SettingSwitch(stringResource(R.string.block_reels_nav), nav, !whole) { nav = it }
            SettingSwitch(stringResource(R.string.block_all_reels), all, !whole) { all = it; if (it) counted = false }
            SettingSwitch(stringResource(R.string.reels_count_limit), counted, !whole) { counted = it; if (it) all = false }
            if (counted && !whole) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FmTextField(count, { count = it.filter(Char::isDigit).take(6) }, label = stringResource(R.string.limit_count), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    FmSegments(listOf(stringResource(R.string.per_session), stringResource(R.string.per_day)), if (daily) 1 else 0, { daily = it == 1 }, Modifier.fillMaxWidth())
                }
            }
            SettingSwitch(stringResource(R.string.allow_dm_reels), dm, !whole && (all || counted)) { dm = it }
            if (dm && counted && !whole) Text(stringResource(R.string.dm_count_exempt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { advanced = false }, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.done)) }
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = change), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f).padding(end = 12.dp), color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = .38f))
        Switch(checked, null, enabled = enabled)
    }
}
