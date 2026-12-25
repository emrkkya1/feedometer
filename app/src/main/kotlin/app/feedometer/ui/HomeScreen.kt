package app.feedometer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.feedometer.R
import app.feedometer.data.*
import app.feedometer.core.rules.Mode
import java.time.*
import app.feedometer.ui.components.FmIconButton as IconButton
import app.feedometer.ui.components.FmTextButton as TextButton
import app.feedometer.ui.components.FmSwitch as Switch
import app.feedometer.ui.components.FmPopover as DropdownMenu
import app.feedometer.ui.components.FmMenuItem as DropdownMenuItem

internal fun groupState(g: RuleGroupEntity, elapsed: Long, boot: String, now: ZonedDateTime): Int = when {
    !g.enabled -> R.string.rule_off
    g.pauseBoot == boot && g.pauseUntil > elapsed -> R.string.paused
    ScheduleCodec.decode(g.schedules).let { it.isNotEmpty() && it.none { s -> s.contains(now) } } -> R.string.rule_scheduled
    else -> R.string.rule_active
}

private val DistributionColors = listOf(Color(0xFF16A6BC), Color(0xFFB178E8), Color(0xFFEB9A38), Color(0xFF549D78), Color(0xFF89949D))

@Composable
internal fun HomeScreen(modifier: Modifier, history: List<UsageEntity>, apps: List<InstalledApp>, groups: List<RuleGroupWithLimits>,
    health: ServiceHealth, enabled: Boolean, elapsed: Long, boot: String, setup: () -> Unit, create: () -> Unit,
    edit: (RuleGroupWithLimits) -> Unit, toggle: (RuleGroupEntity, Boolean) -> Unit,
    pause: (RuleGroupEntity, Boolean) -> Unit, delete: (RuleGroupEntity) -> Unit,
    editsLocked: Boolean = false, togglesLocked: Boolean = false) {
    val context = LocalContext.current
    val now = ZonedDateTime.now()
    val today = history.filter { it.day == now.toLocalDate().toString() && it.feature.isEmpty() }
    val sorted = groups.sortedWith(compareBy<RuleGroupWithLimits> { when (groupState(it.group, elapsed, boot, now)) {
        R.string.rule_active -> 0; R.string.rule_scheduled -> 1; R.string.paused -> 2; else -> 3
    } }.thenBy { it.group.title.lowercase() }.thenBy { it.group.id })
    var deleting by remember { mutableStateOf<RuleGroupEntity?>(null) }
    LazyColumn(modifier, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (editsLocked || togglesLocked) item { Text(stringResource(R.string.strict_change_locked), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
        if (!health.connected || health.error != null) item {
            TextButton(onClick = setup, contentPadding = PaddingValues(0.dp)) {
                Icon(painterResource(UiIcons.Info), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                Text(stringResource(if (health.error != null) R.string.protection_error else if (enabled) R.string.protection_stopped else R.string.monitoring_needed))
            }
        }
        item { TodayUsage(today, apps) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.rules), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = create, enabled = !editsLocked) { Icon(painterResource(UiIcons.Add), stringResource(R.string.new_rule)) }
            }
        }
        if (groups.isEmpty()) item { Text(stringResource(R.string.no_rules_yet), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(sorted, key = { it.group.id }) { bundle ->
            val g = bundle.group
            val state = groupState(g, elapsed, boot, now)
            var menu by remember { mutableStateOf(false) }
            Surface(onClick = { edit(bundle) }, enabled = !editsLocked, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RuleIcon(g.iconKey, Modifier.size(36.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(state), style = MaterialTheme.typography.labelSmall, color = if (state == R.string.rule_active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(g.enabled, { toggle(g, it) }, enabled = !togglesLocked, modifier = Modifier.semantics { contentDescription = context.getString(R.string.enabled_rule) + ": " + g.title })
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(painterResource(UiIcons.More), stringResource(R.string.rule_options)) }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.edit)) }, enabled = !editsLocked, onClick = { menu = false; edit(bundle) })
                                DropdownMenuItem(text = { Text(stringResource(if (state == R.string.paused) R.string.resume else R.string.pause_15)) }, enabled = !togglesLocked, onClick = { menu = false; pause(g, state == R.string.paused) })
                                DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, enabled = !editsLocked, onClick = { menu = false; deleting = g })
                            }
                        }
                    }
                    if (state == R.string.rule_active) RuleProgress(bundle, today, health)
                    val windows = ScheduleCodec.decode(g.schedules)
                    if (windows.isNotEmpty()) Text(windows.joinToString(" · ") { "${it.start}–${it.end}" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    deleting?.let { g -> AlertDialog(onDismissRequest = { deleting = null }, title = { Text(stringResource(R.string.delete)) }, text = { Text(g.title) },
        confirmButton = { TextButton(onClick = { delete(g); deleting = null }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } }) }
}

@Composable
private fun TodayUsage(rows: List<UsageEntity>, apps: List<InstalledApp>) {
    val context = LocalContext.current
    val grouped = rows.groupBy { it.packageName }.mapValues { (_, v) -> v.sumOf { it.millis } }.filterValues { it > 0 }.toList().sortedByDescending { it.second }
    val total = grouped.sumOf { it.second }
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.today_usage), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(context.duration(total), style = MaterialTheme.typography.headlineLarge)
            if (total == 0L) Text(stringResource(R.string.no_recorded_usage), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else {
                val top = grouped.take(3)
                val parts = top.map { it.second } + listOf(grouped.drop(3).sumOf { it.second }).filter { it > 0 }
                val description = grouped.joinToString { (pkg, time) -> "${apps.find { it.packageName == pkg }?.label ?: pkg}: ${context.duration(time)}" }
                Canvas(Modifier.fillMaxWidth().height(10.dp).semantics { contentDescription = description }) {
                    var x = 0f
                    parts.forEachIndexed { i, value ->
                        val width = size.width * (value.toDouble() / total).toFloat()
                        drawRect(DistributionColors[if (i == 3) 4 else i], Offset(x, 0f), Size(width, size.height)); x += width
                    }
                }
                top.forEachIndexed { index, (pkg, time) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(8.dp).background(DistributionColors[index], CircleShape))
                        InstalledAppIcon(pkg, size = 22.dp)
                        Text(apps.find { it.packageName == pkg }?.label ?: pkg, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(context.duration(time), style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (grouped.size > 3) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(8.dp).background(DistributionColors[4], CircleShape))
                    Text(stringResource(R.string.other_apps), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(context.duration(grouped.drop(3).sumOf { it.second }), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun RuleProgress(bundle: RuleGroupWithLimits, today: List<UsageEntity>, health: ServiceHealth) {
    val context = LocalContext.current
    val budgets = bundle.limits.filter { it.mode == Mode.DAILY_TIME.name && it.feature == null && it.limit > 0 }
    val usages = budgets.map { rule -> today.filter { it.packageName == rule.packageName }.sumOf { it.millis }.coerceAtMost(rule.limit) }
    val exhausted = budgets.isNotEmpty() && budgets.indices.any { usages[it] >= budgets[it].limit }
    val blocked = bundle.limits.any { it.id in health.blockedRuleIds }
    val counting = health.connected && bundle.limits.any { it.packageName == health.activePackage }
    if (budgets.isEmpty() && !counting && !blocked) return
    val progress = if (budgets.isEmpty()) if (blocked) 1f else 0f else budgets.indices.maxOf { usages[it].toFloat() / budgets[it].limit }
    val label = when {
        exhausted -> stringResource(R.string.allowance_finished)
        blocked -> stringResource(R.string.restrictions_active)
        counting -> stringResource(R.string.allowance_counting)
        else -> stringResource(R.string.allowance_remaining, context.duration(budgets.indices.minOf { budgets[it].limit - usages[it] }))
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(5.dp),
            color = if (exhausted || blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant)
    }
}
