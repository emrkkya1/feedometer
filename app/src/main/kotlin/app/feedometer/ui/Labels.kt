package app.feedometer.ui

import android.content.Context
import androidx.annotation.StringRes
import app.feedometer.R
import app.feedometer.core.model.Feature
import app.feedometer.core.model.Packages
import app.feedometer.core.rules.Mode
import app.feedometer.data.RuleEntity

@StringRes fun Mode.label(): Int = when (this) {
    Mode.UNLIMITED -> R.string.unlimited
    Mode.BLOCK -> R.string.block
    Mode.DAILY_TIME -> R.string.daily_time
    Mode.HOURLY_TIME -> R.string.hourly_time
    Mode.SESSION_TIME -> R.string.session_time
    Mode.DAILY_OPENS -> R.string.daily_opens
    Mode.DAILY_ITEMS -> R.string.daily_items
    Mode.SESSION_ITEMS -> R.string.session_items
    Mode.DM_ONLY -> R.string.dm_only
    Mode.SINGLE_REEL -> R.string.single_reel
    Mode.OPEN_DELAY -> R.string.open_delay
}

@StringRes fun Feature?.label(): Int = when (this) {
    null -> R.string.whole_app
    Feature.REELS_TAB -> R.string.reels_tab
    Feature.REEL_VIEWER -> R.string.reel_viewer
    Feature.HOME_FEED -> R.string.home_feed
    Feature.EXPLORE -> R.string.explore
    Feature.STORIES -> R.string.stories
    Feature.SEARCH -> R.string.search
    Feature.DIRECT_MESSAGES -> R.string.direct_messages
    Feature.SHORTS_PLAYER -> R.string.shorts_player
    Feature.SHORTS_TAB -> R.string.block_shorts_nav
    Feature.COMMENTS -> R.string.comments
    else -> R.string.experimental
}

fun featuresFor(pkg: String): List<Feature?> = listOf(null) + when (pkg) {
    Packages.INSTAGRAM -> listOf(Feature.REEL_VIEWER, Feature.REELS_TAB, Feature.HOME_FEED, Feature.EXPLORE, Feature.STORIES, Feature.SEARCH, Feature.DIRECT_MESSAGES, Feature.COMMENTS)
    Packages.YOUTUBE -> listOf(Feature.SHORTS_PLAYER)
    else -> emptyList()
}

fun modesFor(feature: Feature?): List<Mode> = listOf(Mode.BLOCK, Mode.DAILY_TIME, Mode.HOURLY_TIME, Mode.SESSION_TIME) +
    (if (feature == null) listOf(Mode.DAILY_OPENS, Mode.OPEN_DELAY) else emptyList()) +
    (if (feature == Feature.REEL_VIEWER) listOf(Mode.DAILY_ITEMS, Mode.DM_ONLY, Mode.SINGLE_REEL) else emptyList()) + Mode.UNLIMITED

fun Context.duration(millis: Long): String {
    val minutes = millis.coerceAtLeast(0) / 60_000
    return when {
        millis == 0L -> getString(R.string.zero_minutes)
        minutes == 0L -> getString(R.string.less_than_minute)
        minutes < 60 -> getString(R.string.minutes_format, minutes)
        else -> getString(R.string.hours_minutes_format, minutes / 60, minutes % 60)
    }
}

fun Context.ruleSummary(entity: RuleEntity): String = runCatching {
    val rule = entity.domain()
    val mode = getString(rule.mode.label())
    when (rule.mode) {
        Mode.DAILY_TIME, Mode.HOURLY_TIME, Mode.SESSION_TIME -> getString(R.string.rule_summary_minutes, mode, rule.limit / 60_000)
        Mode.OPEN_DELAY -> getString(R.string.rule_summary_seconds, mode, rule.limit / 1000)
        Mode.DAILY_OPENS, Mode.DAILY_ITEMS, Mode.SESSION_ITEMS -> getString(R.string.rule_summary_count, mode, rule.limit)
        else -> mode
    }
}.getOrDefault(getString(R.string.operation_failed))

fun Context.limitSummary(rows: List<RuleEntity>): String = rows.joinToString(" · ") { row ->
    val feature = row.feature?.let { Feature.valueOf(it) }
    val summary = if (feature == null) ruleSummary(row) else "${getString(feature.label())}: ${ruleSummary(row)}"
    if (row.exemptDm) "$summary (${getString(R.string.dm_exempt_short)})" else summary
}
