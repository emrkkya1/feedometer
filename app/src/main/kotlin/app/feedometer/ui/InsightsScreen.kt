package app.feedometer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.feedometer.R
import app.feedometer.core.model.Feature
import app.feedometer.data.*
import java.time.*
import java.time.format.DateTimeFormatter
import app.feedometer.ui.components.FmSegments

@Composable
fun InsightsScreen(modifier: Modifier, history: List<UsageEntity>, apps: List<InstalledApp>) {
    val context = LocalContext.current
    var period by rememberSaveable { mutableIntStateOf(7) }
    val today = LocalDate.now()
    val dates = (period - 1 downTo 0).map { today.minusDays(it.toLong()) }
    val rows = history.filter { it.day >= dates.first().toString() && it.day <= today.toString() }
    val appRows = rows.filter { it.feature.isEmpty() }
    val total = appRows.sumOf { it.millis }
    val daily = dates.map { day -> appRows.filter { it.day == day.toString() }.sumOf { it.millis } }
    val hours = (0..23).map { h -> appRows.filter { Instant.ofEpochMilli(it.hourStart).atZone(ZoneId.systemDefault()).hour == h }.sumOf { it.millis } }
    val grouped = appRows.groupBy { it.packageName }.entries.sortedByDescending { it.value.sumOf { r -> r.millis } }
    LazyColumn(modifier, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item {
            Text(stringResource(R.string.insights), style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(14.dp))
            FmSegments(listOf(stringResource(R.string.period_day), stringResource(R.string.period_week), stringResource(R.string.period_month)),
                listOf(1, 7, 30).indexOf(period), { period = listOf(1, 7, 30)[it] }, Modifier.fillMaxWidth())
        }
        item {
            Text(stringResource(R.string.recorded_time), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text(context.duration(total), style = MaterialTheme.typography.headlineLarge)
            if (period > 1) Text("${stringResource(R.string.daily_average)} · ${context.duration(total / period)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (total == 0L) Text(stringResource(R.string.no_recorded_usage), style = MaterialTheme.typography.bodySmall)
        }
        if (period > 1) item {
            UsageBarChart(stringResource(R.string.usage_trend), daily,
                dates.map { it.format(DateTimeFormatter.ofPattern("d MMM")) }, dates.map { it.dayOfMonth.toString() }, if (period == 7) 1 else 5)
        }
        item { UsageBarChart(stringResource(R.string.hourly_distribution), hours, (0..23).map { "%02d:00".format(it) }, (0..23).map { "%02d".format(it) }, 6) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(rows.filter { it.feature in setOf(Feature.REEL_VIEWER.name, Feature.SHORTS_PLAYER.name) }.sumOf { it.items }.toString(), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.watched_items), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(Modifier.weight(1f)) {
                    Text(appRows.sumOf { it.opens }.toString(), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.app_opens), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Text(stringResource(R.string.period_apps), style = MaterialTheme.typography.titleLarge) }
        items(grouped, key = { it.key }) { (pkg, usage) ->
            val time = usage.sumOf { it.millis }
            val share = if (total > 0) (100.0 * time / total).toInt() else 0
            AppUsageRow(pkg, apps.find { it.packageName == pkg }?.label ?: pkg, "${context.duration(time)} · $share%")
        }
    }
}

/** Tap for exact values; the full labeled series is exposed to accessibility. */
@Composable
private fun UsageBarChart(title: String, values: List<Long>, descriptions: List<String>, labels: List<String>, labelStride: Int) {
    val context = LocalContext.current
    var selected by remember(values.size, title) { mutableIntStateOf(values.indexOfLast { it > 0 }.coerceAtLeast(0)) }
    val index = selected.coerceIn(0, values.lastIndex)
    val primary = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outlineVariant
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(60_000)
    val accessible = values.indices.joinToString { "${descriptions[it]}: ${context.duration(values[it])}" }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("${max / 60_000} ${stringResource(R.string.chart_minutes)}", style = MaterialTheme.typography.labelSmall, color = muted)
        }
        Text("${descriptions[index]} · ${context.duration(values[index])}", style = MaterialTheme.typography.bodySmall, color = muted)
        Canvas(Modifier.fillMaxWidth().height(152.dp).semantics { contentDescription = accessible }.pointerInput(values.size) {
            detectTapGestures { p -> selected = ((p.x / size.width) * values.size).toInt().coerceIn(0, values.lastIndex) }
        }) {
            repeat(3) { i ->
                val y = size.height * i / 2f
                drawLine(line.copy(alpha = .6f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            val slot = size.width / values.size
            values.forEachIndexed { i, value ->
                val height = size.height * (value.toDouble() / max).toFloat()
                if (height > 0) drawRoundRect(if (i == index) primary else primary.copy(alpha = .35f),
                    Offset(i * slot + slot * .18f, size.height - height), Size(slot * .64f, height), CornerRadius(3.dp.toPx()))
            }
        }
        Row { labels.forEachIndexed { i, label -> Text(if (i % labelStride == 0 || i == labels.lastIndex) label else "", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, color = muted, maxLines = 1) } }
    }
}
