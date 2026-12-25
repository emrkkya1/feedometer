package app.feedometer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.feedometer.R
import app.feedometer.updates.*
import app.feedometer.core.strict.*
import app.feedometer.ui.components.FmIconButton as IconButton
import app.feedometer.ui.components.FmTextButton as TextButton
import app.feedometer.ui.components.FmNavigationBar
import app.feedometer.ui.components.FmNavigationItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedometerApp(vm: MainViewModel = viewModel()) {
    val updates: UpdateViewModel = viewModel()
    val updateState by updates.state.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val health by vm.health.collectAsStateWithLifecycle()
    val enabled by vm.enabled.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val strict by vm.strict.collectAsStateWithLifecycle()
    val elapsed by vm.elapsed.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var initialPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var disclosure by rememberSaveable { mutableStateOf(false) }
    var strictOpen by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(settings.loaded, settings.automaticUpdates) { if (settings.loaded && settings.automaticUpdates) updates.check() }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) {
            vm.refreshPermission()
            if (vm.settings.value.loaded && vm.settings.value.automaticUpdates) updates.check()
        } }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(context.getString(it)) } }
    val setup = { if (settings.disclosed) vm.openAccessibility() else disclosure = true; Unit }
    fun guardedUi(action: LockedAction, task: () -> Unit) {
        if (vm.strictBlocks(action)) { vm.showStrictMessage(); strictOpen = true } else task()
    }
    BackHandler(settingsOpen) { settingsOpen = false }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, topBar = {
        TopAppBar(title = {
            if (settingsOpen) Text(stringResource(R.string.settings))
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(R.drawable.ic_brand_mark), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                BrandWordmark(Modifier.weight(1f))
            }
        }, navigationIcon = {
            if (settingsOpen) IconButton(onClick = { settingsOpen = false }) { Icon(painterResource(UiIcons.Back), stringResource(R.string.back)) }
        }, actions = {
            if (!settingsOpen) IconButton(onClick = { settingsOpen = true }) { Icon(painterResource(UiIcons.Settings), stringResource(R.string.settings)) }
        }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
    }, bottomBar = {
        if (!settingsOpen) {
            val labels = listOf(R.string.home_title, R.string.insights, R.string.focus)
            val icons = listOf(UiIcons.Home, UiIcons.Insights, UiIcons.Focus)
            FmNavigationBar(labels.mapIndexed { i, label -> FmNavigationItem(icons[i], stringResource(label)) }, tab.coerceIn(0, 2), { tab = it })
        }
    }) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize()
        if (settingsOpen) SettingsScreen(modifier, setup, vm::eraseHistory, settings.automaticUpdates, vm::setAutomaticUpdates,
            updateState, { updates.check(manual = true) }, health.connected, updates::show, { strictOpen = true },
            strict.locked(elapsed, vm.boot, vm.appSchedulesActive()), historyLocked = vm.strictBlocks(LockedAction.ERASE_HISTORY))
        else when (tab.coerceIn(0, 2)) {
            0 -> HomeScreen(modifier, history, apps, groups, health, enabled, elapsed, vm.boot, setup,
                create = { guardedUi(LockedAction.EDIT_RULES) { initialPackage = null; creating = true } },
                edit = { bundle -> guardedUi(LockedAction.EDIT_RULES) { editingId = bundle.group.id } },
                toggle = vm::toggleGroup, pause = vm::pauseGroup, delete = vm::deleteGroup,
                editsLocked = vm.strictBlocks(LockedAction.EDIT_RULES), togglesLocked = vm.strictBlocks(LockedAction.TOGGLE_PAUSE))
            1 -> InsightsScreen(modifier, history, apps)
            2 -> FocusScreen(modifier, apps, settings, health.connected, elapsed, vm.boot, vm::startFocus, vm::endFocus, controlsLocked = vm.strictBlocks(LockedAction.END_FOCUS))
        }
    }
    if (creating || editingId != null) GroupEditor(apps, groups.find { it.group.id == editingId }, initialPackage,
        dismiss = { creating = false; editingId = null; initialPackage = null },
        save = { group, limits, failed -> vm.saveGroup(group, limits, complete = { creating = false; editingId = null }, failed = failed) })
    if (disclosure) AlertDialog(onDismissRequest = { disclosure = false }, title = { Text(stringResource(R.string.disclosure_title)) },
        text = { Text(stringResource(R.string.disclosure_body), modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = { disclosure = false; vm.openAccessibility(accept = true) }) { Text(stringResource(R.string.agree_continue)) } },
        dismissButton = { TextButton(onClick = { disclosure = false }) { Text(stringResource(R.string.cancel)) } })
    UpdateDialog(updateState, updates)
    if (strictOpen) StrictModeScreen(strict, elapsed, vm.boot, vm.appSchedulesActive(), health.connected,
        { strictOpen = false }, vm::activateStrict, vm::beginStrictUnlock, vm::unlockStrict)
}

@Composable
internal fun SectionTitle(title: String) { Text(title, style = MaterialTheme.typography.titleMedium) }

@Composable
internal fun InfoCard(title: String, body: String) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun AppUsageRow(packageName: String, label: String, value: String, onClick: (() -> Unit)? = null) {
    val modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Row(modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        InstalledAppIcon(packageName, size = 36.dp)
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}
