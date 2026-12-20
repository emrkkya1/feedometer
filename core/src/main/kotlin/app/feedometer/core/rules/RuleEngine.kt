package app.feedometer.core.rules

import app.feedometer.core.model.Detection
import app.feedometer.core.model.Feature
import app.feedometer.core.origin.ReelAccess
import java.time.ZonedDateTime

enum class Reason { COMPLETE_BLOCK, DAILY_TIME, HOURLY_TIME, SESSION_TIME, OPEN_COUNT, ITEM_COUNT, ORIGIN, NEXT_REEL, FOCUS, DELAY, WEBSITE }

sealed interface Decision {
    data object Allow : Decision
    data class Block(val reason: Reason, val ruleIds: Set<String>, val feature: Feature?) : Decision
    data class Wait(val remainingMillis: Long, val ruleIds: Set<String>) : Decision
}

data class Evaluation(
    val detection: Detection,
    val now: ZonedDateTime,
    val elapsedMillis: Long,
    val bootId: String,
    val usage: Map<Scope, Usage> = emptyMap(),
    val pauses: List<RulePause> = emptyList(),
    val focus: FocusSession? = null,
    val reelAccess: ReelAccess = ReelAccess.Unverified,
    val openingElapsedMillis: Long? = null,
)

/** Evaluates every applicable rule; an exception in one scope cannot cancel another. */
class RuleEngine {
    fun evaluate(rules: List<Rule>, context: Evaluation): Decision {
        val pkg = context.detection.packageName
        context.focus?.let { focus ->
            if (focus.bootId == context.bootId && context.elapsedMillis < focus.untilElapsedMillis && pkg in focus.packages) {
                return Decision.Block(Reason.FOCUS, emptySet(), null)
            }
        }
        val paused = context.pauses.filter {
            it.bootId == context.bootId && context.elapsedMillis < it.untilElapsedMillis
        }.map { it.ruleId }.toSet()
        val active = rules.filter { it.id !in paused && it.scope.packageName == pkg && it.activeAt(context.now) }
        // An entry's app-time row is an allowance gate when it has feature restrictions.
        // Keep all siblings available during the allowance; never promote the gate to
        // a whole-app block. Entry IDs isolate independent entries and legacy rules.
        val gated = active.filter { it.entryId.isNotEmpty() }.groupBy { it.entryId }
            .filterValues { rows -> rows.any { it.scope.feature != null } && rows.any { it.scope.feature == null && it.mode == Mode.DAILY_TIME } }
        val matches = active.filter { rule ->
            val siblings = gated[rule.entryId]
            val gate = siblings?.firstOrNull { it.scope.feature == null && it.mode == Mode.DAILY_TIME }
            val available = gate == null || (context.usage[gate.scope]?.dailyMillis ?: 0) >= gate.limit
            available && rule !== gate &&
                (rule.scope.feature == null || rule.scope.feature in context.detection.features)
        }
        val blocks = matches.mapNotNull { rule ->
            val usage = context.usage[rule.scope] ?: Usage()
            // A DM exception belongs to this limit only; another rule/group still
            // blocks independently. Provenance stops applying after a pager advance.
            if (rule.exemptDm && (context.reelAccess as? ReelAccess.Permitted)?.fromDm == true) return@mapNotNull null
            val reason = when (rule.mode) {
                Mode.UNLIMITED, Mode.OPEN_DELAY -> null
                Mode.BLOCK -> Reason.COMPLETE_BLOCK
                Mode.DAILY_TIME -> Reason.DAILY_TIME.takeIf { usage.dailyMillis >= rule.limit }
                Mode.HOURLY_TIME -> Reason.HOURLY_TIME.takeIf { usage.hourlyMillis >= rule.limit }
                Mode.SESSION_TIME -> Reason.SESSION_TIME.takeIf { usage.sessionMillis >= rule.limit }
                // Entries are incremented before evaluation. The Nth entry is allowed.
                Mode.DAILY_OPENS -> Reason.OPEN_COUNT.takeIf { usage.dailyOpens > rule.limit }
                // Counter includes the entered item; the Nth may finish, the next is blocked.
                Mode.DAILY_ITEMS -> Reason.ITEM_COUNT.takeIf { (usage.dailyItems - if (rule.exemptDm) usage.dailyDmItems else 0).coerceAtLeast(0) > rule.limit }
                Mode.SESSION_ITEMS -> Reason.ITEM_COUNT.takeIf { (usage.sessionItems - if (rule.exemptDm) usage.sessionDmItems else 0).coerceAtLeast(0) > rule.limit }
                Mode.DM_ONLY -> when (context.reelAccess) {
                    is ReelAccess.Permitted -> Reason.ORIGIN.takeUnless { context.reelAccess.fromDm }
                    ReelAccess.Denied -> Reason.NEXT_REEL
                    ReelAccess.Unverified -> Reason.ORIGIN
                }
                Mode.SINGLE_REEL -> when (context.reelAccess) {
                    is ReelAccess.Permitted -> null
                    ReelAccess.Denied -> Reason.NEXT_REEL
                    ReelAccess.Unverified -> Reason.ORIGIN
                }
            }
            reason?.let { rule to it }
        }
        if (blocks.isNotEmpty()) {
            // Whole-app restriction wins the presentation scope; all blockers remain recorded.
            val primary = blocks.sortedWith(compareBy({ it.first.scope.feature != null }, { it.first.id })).first()
            return Decision.Block(primary.second, blocks.map { it.first.id }.toSet(), primary.first.scope.feature)
        }
        val waits = matches.filter { it.mode == Mode.OPEN_DELAY }.mapNotNull { rule ->
            context.openingElapsedMillis?.takeIf { it <= context.elapsedMillis }?.let { opened ->
                (rule.limit - (context.elapsedMillis - opened)).takeIf { it > 0 }?.let { rule.id to it }
            }
        }
        return waits.maxOfOrNull { it.second }?.let { remaining ->
            Decision.Wait(remaining, waits.map { it.first }.toSet())
        } ?: Decision.Allow
    }
}
