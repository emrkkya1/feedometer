package app.feedometer.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.*
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import app.feedometer.FeedometerApplication
import app.feedometer.core.detection.*
import app.feedometer.core.enforcement.*
import app.feedometer.core.model.*
import app.feedometer.core.origin.*
import app.feedometer.core.rules.*
import app.feedometer.core.tracking.*
import app.feedometer.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.selects.select
import java.time.*
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicBoolean

class FeedometerService : AccessibilityService() {
    private val app get() = application as FeedometerApplication
    private val repository get() = app.repository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val important = Channel<AccessibilityEvent>(64, onUndeliveredElement = { recycle(it) })
    private val refresh = Channel<Unit>(Channel.CONFLATED)
    private val generation = AtomicLong(0)
    @Volatile private var requestedPackage: String? = null
    private lateinit var overlay: BlockOverlay
    private lateinit var partialOverlays: PartialOverlays
    private val tracker = UsageTracker()
    private val visitItems = AppVisitItems()
    private var pausedBySystemUi = false
    private val reels = ReelSession()
    private val engine = RuleEngine()
    private val exits = ExitController()
    private var exitFailed = false
    private val adapters = listOf(InstagramAdapter(), YouTubeAdapter()).associateBy { it.packageName }
    @Volatile private var currentPackage: String? = null
    private var detection: Detection? = null
    private var openingElapsed: Long? = null
    private var viewerEntered = 0L
    private val pagerMotion = PagerMotion()
    private var lastBlock: String? = null
    private var receiverRegistered = false
    private var boot = ""
    private val interrupted = AtomicBoolean(false)
    private var sessionJob: Job? = null
    private var transitionRefreshJob: Job? = null
    private val diagnostics by lazy { ObservationDiagnostics(this) { refresh.trySend(Unit) } }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            generation.incrementAndGet()
            if (intent?.action == Intent.ACTION_SCREEN_OFF) requestedPackage = null
            if (intent?.action == Intent.ACTION_SCREEN_OFF) interrupted.set(true)
            hideCovers()
            refresh.trySend(Unit)
        }
    }

    override fun onServiceConnected() {
        if (sessionJob?.isActive == true) return
        hideCovers()
        overlay = BlockOverlay(this)
        partialOverlays = PartialOverlays(this)
        try { diagnostics.start() } catch (_: Exception) { }
        boot = bootId()
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(this, screenReceiver, IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT)
            }, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
        sessionJob = scope.launch {
            try {
                repository.ready.await()
                // DataStore's first disk read must precede the consent check.
                app.settings.state.first { it.disclosed }
                repository.health.value = ServiceHealth(connected = true)
                launch { repository.rules.collect { refresh.trySend(Unit) } }
                launch { app.settings.state.collect { refresh.trySend(Unit) } }
                launch {
                    while (isActive) {
                        delay(if (currentPackage != null) 1_000 else 3_000)
                        try { app.strict.refresh() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
                        refresh.trySend(Unit)
                    }
                }
                while (isActive) {
                    val event = important.tryReceive().getOrNull() ?: select<AccessibilityEvent?> {
                        important.onReceive { it }
                        refresh.onReceive { null }
                    }
                    try { observe(event) }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) {
                        repository.health.value = ServiceHealth(connected = true, error = "observation")
                        withContext(Dispatchers.Main) { hideCovers() }
                        tracker.reset(); reels.reset(); currentPackage = null; detection = null
                    } finally { event?.let(::recycle) }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { repository.health.value = ServiceHealth(error = "storage") }
            finally {
                withContext(NonCancellable) {
                    try { repository.record(tracker.update(null, clock()), ZoneId.systemDefault()) } catch (_: Exception) { }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        if (!::overlay.isInitialized) return
        val pkg = event.packageName?.toString()
        val ownActivityEvent = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            pkg == packageName && event.className?.toString()?.endsWith("MainActivity") == true
        // Covers must not feed their own content/label events back into detection.
        if (pkg == packageName && !ownActivityEvent) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != null) {
            val isOwnActivity = ownActivityEvent
            val isApp = repository.apps.value.any { it.packageName == pkg }
            val isSystem = pkg in repository.protectedPackages.value && pkg != packageName
            if ((isOwnActivity || isApp || isSystem) && pkg != requestedPackage) {
                requestedPackage = pkg
                generation.incrementAndGet()
                hideCovers()
            }
        }
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED || event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED || event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val copy = AccessibilityEvent.obtain(event)
            if (!important.trySend(copy).isSuccess) copy.recycle()
        } else refresh.trySend(Unit)
        // Navigation clicks/focus can precede the updated tree. Retry briefly rather
        // than waiting for the heartbeat when Instagram settles without a useful event.
        // Only clicks and focus/state changes qualify: mounting our own windows must not create
        // a self-sustaining add/remove/content polling loop.
        val focusChanged = android.os.Build.VERSION.SDK_INT >= 28 &&
            event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED &&
            event.windowChanges and (android.view.accessibility.AccessibilityEvent.WINDOWS_CHANGE_ACTIVE or
                android.view.accessibility.AccessibilityEvent.WINDOWS_CHANGE_FOCUSED) != 0
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || focusChanged) {
            transitionRefreshJob?.cancel()
            transitionRefreshJob = scope.launch {
                for (wait in listOf(50L, 100L)) {
                    delay(wait)
                    refresh.trySend(Unit)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun observe(event: AccessibilityEvent?) {
        val g = generation.get()
        val now = clock()
        val zone = ZoneId.systemDefault()
        if (interrupted.getAndSet(false)) {
            repository.record(tracker.update(null, now), zone)
            tracker.reset(); reels.reset(); visitItems.reset(); detection = null; currentPackage = null; pagerMotion.reset(); lastBlock = null
        }
        val interactive = getSystemService(PowerManager::class.java).isInteractive
        var root = if (interactive) rootInActiveWindow else null
        // IME focus is not an application switch. Never fall back under our own
        // activity or System UI, which would resurrect a cover over another app.
        if (root != null && root.packageName?.toString() !in setOf(packageName, "com.android.systemui", "com.android.settings") &&
            repository.apps.value.none { it.packageName == root?.packageName?.toString() } &&
            windows.any { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD }) {
            val underlying = windows.firstOrNull { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused }?.root
            if (underlying?.packageName?.toString() == currentPackage) { root.recycle(); root = underlying }
            else underlying?.recycle()
        }
        val pkg = root?.packageName?.toString()
        val launchable = repository.apps.value.any { it.packageName == pkg }
        if (root == null || !launchable || pkg == packageName) {
            val unlocked = interactive && !getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
            val underlying = if (unlocked && pkg == "com.android.systemui") windows.firstOrNull {
                it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION
            }?.root else null
            val transientSystemUi = underlying?.packageName?.toString()?.let { it == currentPackage } == true
            underlying?.recycle()
            // A shade/keyboard or an incomplete transition isn't a new app visit.
            // A confirmed launcher/settings/other-app destination or lock is.
            if (!interactive || getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked ||
                (pkg != null && pkg != "com.android.systemui")) visitItems.reset()
            root?.recycle()
            try { diagnostics.trace(event?.eventType ?: 0, null, -1, 0, 0, "NO_TRACKED_ROOT", reels.access.toString()) } catch (_: Exception) { }
            try { diagnostics.observe(null, null, null, null) } catch (_: Exception) { }
            repository.record(tracker.update(null, now), zone)
            pausedBySystemUi = transientSystemUi
            repository.health.value = repository.health.value.copy(activePackage = null, blockedRuleIds = emptySet())
            if (!transientSystemUi) {
                if (!interactive || pkg != null) exits.reset()
                reels.reset(); detection = null; currentPackage = null; openingElapsed = null; pagerMotion.reset(); lastBlock = null
            }
            withContext(Dispatchers.Main) { hideCovers() }
            return
        }
        try {
            if (g != generation.get()) return
            val resumingFromSystemUi = pausedBySystemUi && currentPackage == pkg
            pausedBySystemUi = false
            if (currentPackage != pkg) {
                exits.reset()
                reels.reset(); pagerMotion.reset(); viewerEntered = 0; lastBlock = null
                currentPackage = pkg
                openingElapsed = now.elapsedMillis
            }
            visitItems.enter(pkg!!)
            val prior = detection?.takeIf { it.packageName == pkg }
            if (pkg == Packages.INSTAGRAM && event != null && event.packageName?.toString() == pkg &&
                event.className?.toString()?.let { it.startsWith("com.instagram.") && it.endsWith("UrlHandlerActivity") } == true) {
                reels.externalReelIntent(now.elapsedMillis)
            }
            val timely = event != null && SystemClock.uptimeMillis() - event.eventTime in 0..2_000
            val source = if (timely && event.packageName?.toString() == pkg && event.windowId == root.windowId) NodeReader.sourceEvidence(event.source) else SourceEvidence()
            val sourceIds = source.ancestorIds
            // A verified click on another Instagram tab invalidates the Home cover
            // immediately; do not wait for a full tree read or persisted accounting.
            // This never reveals Reels by removing its independent button cover.
            val leavingHome = pkg == Packages.INSTAGRAM && event?.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED &&
                sourceIds.any { it in setOf("direct_tab", "search_tab", "profile_tab") }
            if (leavingHome) {
                withContext(Dispatchers.Main) {
                    if (g == generation.get()) partialOverlays.hideFeed()
                }
            }
            if (pkg == Packages.INSTAGRAM && event?.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
                if (sourceIds.any { it in setOf("reel_share_item_view", "direct_reel_share_legibility_gradient_footer") }) reels.sharedReelTapped(now.elapsedMillis)
                val origin = when (prior?.screen) {
                    Screen.HOME_FEED -> ReelOrigin.HOME
                    Screen.PROFILE -> ReelOrigin.PROFILE
                    Screen.EXPLORE -> ReelOrigin.EXPLORE
                    else -> null
                }
                if (origin != null && sourceIds.any { it in setOf("clips_thumbnail", "clips_grid_item") }) reels.reelTapped(origin, now.elapsedMillis)
            }
            val window = adapters[pkg]?.let {
                val snapshot = NodeReader.snapshot(root, g)
                snapshot.copy(viewport = snapshot.viewport.intersect(physicalDisplay()) ?: Bounds(0, 0, 0, 0))
            }
            var current = window?.let { adapters.getValue(pkg!!).classify(it) }
                ?: Detection(pkg!!, Screen.UNKNOWN, windowId = root.windowId, generation = g)
            // Also handle swipes/back navigation without a tab-click event. Avoid
            // an extra geometry pass/main-thread hop on the Home return path.
            if (!leavingHome && prior?.screen == Screen.HOME_FEED && current.screen != Screen.HOME_FEED) {
                withContext(Dispatchers.Main) {
                    if (g == generation.get()) partialOverlays.hideFeed()
                }
            }
            // Comments remain part of the active Reel budget, but their scroll source is not a pager.
            if (current.screen == Screen.COMMENTS && prior?.features?.contains(Feature.REEL_VIEWER) == true) {
                current = current.copy(features = current.features + Feature.REEL_VIEWER)
            }
            val isViewer = current.screen in setOf(Screen.REEL_VIEWER, Screen.REELS_TAB, Screen.SHORTS_PLAYER)
            val wasViewer = prior?.screen in setOf(Screen.REEL_VIEWER, Screen.REELS_TAB, Screen.SHORTS_PLAYER, Screen.COMMENTS)
            if (isViewer && !wasViewer) { viewerEntered = now.elapsedMillis; pagerMotion.reset() }
            val pagerSource = source.directId in setOf("clips_viewer_view_pager", "reel_recycler", "reel_watch_fragment_root")
            val index = event?.fromIndex?.takeIf { it >= 0 }
            val advanced = if (event?.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && pagerSource && isViewer) {
                val dx = if (android.os.Build.VERSION.SDK_INT >= 28) event.scrollDeltaX else 0
                val dy = if (android.os.Build.VERSION.SDK_INT >= 28) event.scrollDeltaY else 0
                pagerMotion.observe(index, dx, dy, resources.displayMetrics.heightPixels, now.elapsedMillis - viewerEntered, now.elapsedMillis) && wasViewer
            } else false
            val dmReply = "reply_bar_edittext" in current.evidence && "reply_bar_container_scroll_view" in current.evidence
            val reelAccess = if (pkg == Packages.INSTAGRAM) reels.observe(ReelObservation(current.screen, current.windowId, now.elapsedMillis, Feature.REELS_TAB in current.features, advanced, pagerSource, dmReply)) else ReelAccess.Unverified
            if (event != null) try {
                diagnostics.trace(event.eventType, source.directId, event.fromIndex,
                    if (android.os.Build.VERSION.SDK_INT >= 28) event.scrollDeltaX else 0,
                    if (android.os.Build.VERSION.SDK_INT >= 28) event.scrollDeltaY else 0,
                    current.screen.name, reelAccess.toString())
            } catch (_: Exception) { }
            val nextSurface = TrackedSurface(pkg!!, current.features)
            // Account only actual observed viewing, not time behind our own cover.
            val tracking = tracker.update(nextSurface, now)
            // Exposure-session clocks continue behind a cover, preventing a session
            // cap from resetting itself and oscillating between block and allow.
            repository.record(if (lastBlock == null) tracking else tracking.copy(segments = tracking.segments.filter { it.scope.feature == null }), zone)
            if (tracking.openedPackage != null && !resumingFromSystemUi) repository.event(Scope(pkg), now.wall, zone, opens = 1)
            val viewerFeature = when {
                Feature.REEL_VIEWER in current.features -> Feature.REEL_VIEWER
                Feature.SHORTS_PLAYER in current.features -> Feature.SHORTS_PLAYER
                else -> null
            }
            if (viewerFeature != null && isViewer && (prior?.features?.contains(viewerFeature) != true || advanced)) {
                val fromDm = (reelAccess as? ReelAccess.Permitted)?.fromDm == true
                if (pkg == Packages.INSTAGRAM) visitItems.item(fromDm)
                repository.event(Scope(pkg, viewerFeature), now.wall, zone, items = 1, dmItems = if (fromDm) 1 else 0)
            }
            val rows = repository.dao.usage(now.wall.atZone(zone).toLocalDate().toString(), pkg)
            val hour = now.wall.atZone(zone).truncatedTo(ChronoUnit.HOURS).toInstant().toEpochMilli()
            val records = repository.rules.value
            val parsed = records.map { runCatching { it.domain() } }
            val policies = parsed.mapNotNull { it.getOrNull() }
            val grouped = rows.groupBy { it.feature }
            val features = grouped.keys + policies.filter { it.scope.packageName == pkg }.map { it.scope.feature?.name.orEmpty() }
            val usages = features.associate { feature ->
                val buckets = grouped[feature].orEmpty()
                val f = feature.takeIf(String::isNotEmpty)?.let(Feature::valueOf)
                Scope(pkg, f) to Usage(buckets.sumOf { it.millis }, buckets.filter { it.hourStart == hour }.sumOf { it.millis }, tracker.sessionMillis(f, now.elapsedMillis), buckets.sumOf { it.opens }, buckets.sumOf { it.items },
                    sessionItems = if (f == Feature.REEL_VIEWER) visitItems.items else 0,
                    dailyDmItems = buckets.sumOf { it.dmItems }, sessionDmItems = if (f == Feature.REEL_VIEWER) visitItems.dmItems else 0)
            }
            val evaluation = Evaluation(current, now.wall.atZone(zone), now.elapsedMillis, boot, usages,
                records.map { RulePause(it.id, it.pauseBoot, it.pauseUntil) }, app.settings.state.value.focus(boot, now.elapsedMillis), reelAccess, openingElapsed)
            val appDecision = engine.evaluate(policies, evaluation)
            val websitePolicies = policies.filter { it.scope.packageName.startsWith(Websites.PREFIX) }
            val host = if (websitePolicies.isNotEmpty()) NodeReader.browserHost(root) else null
            val websiteDecision = host?.let { domain ->
                websitePolicies.filter { Websites.matches(domain, Websites.domain(it.scope.packageName)) }.map { rule ->
                    engine.evaluate(listOf(rule), evaluation.copy(detection = current.copy(packageName = rule.scope.packageName, features = emptySet()), focus = null))
                }.filterIsInstance<Decision.Block>().firstOrNull()?.copy(reason = Reason.WEBSITE)
            }
            val decision = websiteDecision ?: appDecision
            // Button availability is policy, not evidence that the user is watching Reels.
            // Evaluate only tab-specific rules; never turn DM-only/viewer rules into tab covers.
            val tabFeature = if (pkg == Packages.YOUTUBE) Feature.SHORTS_TAB else Feature.REELS_TAB
            val tabDecision = if (pkg in setOf(Packages.INSTAGRAM, Packages.YOUTUBE)) engine.evaluate(
                policies,
                evaluation.copy(detection = current.copy(features = setOf(tabFeature)), focus = null)
            ) else Decision.Allow
            val globalBlock = decision is Decision.Wait || (decision is Decision.Block && decision.feature == null)
            val candidates = if (window != null && !globalBlock && pkg == Packages.YOUTUBE) YouTubeCoverPlanner.plan(window, current,
                safeBounds(physicalDisplay()), tabDecision is Decision.Block && tabDecision.feature == tabFeature)
            else if (window != null && !globalBlock) InstagramCoverPlanner.plan(window, current, safeBounds(physicalDisplay()),
                blockFeed = !leavingHome && decision is Decision.Block && decision.feature == Feature.HOME_FEED,
                blockReelsButton = tabDecision is Decision.Block && tabDecision.feature == tabFeature,
                blockExplore = decision is Decision.Block && decision.feature == Feature.EXPLORE) else emptyList()
            val partialFeed = candidates.any { it.kind in setOf(PartialCoverKind.HOME_FEED, PartialCoverKind.EXPLORE_GRID) }
            val partialOnly = decision is Decision.Block && decision.feature in setOf(Feature.HOME_FEED, Feature.EXPLORE)
            val shouldExit = decision is Decision.Block && !partialOnly
            if (!shouldExit) { exits.reset(); exitFailed = false }
            // The large cover owns the whole app region; do not mount another
            // tab marker above it merely because Instagram still exposes its tabs.
            val planned = if (decision == Decision.Allow || partialFeed) candidates else emptyList()
            detection = current
            val blockKey = when (decision) {
                Decision.Allow -> null
                is Decision.Block -> "${decision.reason}:${decision.feature}:${decision.ruleIds.sorted()}"
                is Decision.Wait -> "delay:${decision.ruleIds.sorted()}"
            }
            val newlyBlocked = blockKey != null && lastBlock != blockKey
            lastBlock = blockKey
            // Large block surfaces fill the safe app viewport. Only the separately
            // planned partial covers preserve Instagram headers/navigation.
            val region = safeBounds(window?.viewport ?: run {
                val rect = android.graphics.Rect().also(root::getBoundsInScreen)
                Bounds(rect.left, rect.top, rect.right, rect.bottom)
            })
            withContext(Dispatchers.Main) {
                if (g != generation.get()) hideCovers()
                else {
                    if (shouldExit && decision is Decision.Block) {
                        overlay.hide()
                        val action = exits.next("$pkg:${decision.feature}:${decision.ruleIds.sorted()}", decision.feature == null && decision.reason != Reason.WEBSITE, now.elapsedMillis)
                        if (action != null) exitFailed = !performGlobalAction(if (action == ExitAction.HOME) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK)
                    } else if (decision == Decision.Allow || partialOnly || partialFeed || (leavingHome && decision is Decision.Block && decision.feature == Feature.HOME_FEED)) overlay.hide()
                    else overlay.show(region, decision)
                    partialOverlays.show(planned)
                }
            }
            // Accounting of the block occurrence and debug export must not delay
            // the visual response. Budget usage was still persisted/read before evaluation.
            if (newlyBlocked) repository.event(Scope(pkg), now.wall, zone, blocked = 1)
            try { diagnostics.observe(window, current, decision, region.takeUnless { decision == Decision.Allow || partialOnly || shouldExit || partialFeed }, planned) }
            catch (_: Exception) { }
            repository.health.value = ServiceHealth(connected = true, error = if (parsed.any { it.isFailure }) "configuration" else if (exitFailed) "navigation" else null, lastObservationElapsed = now.elapsedMillis,
                activePackage = pkg, blockedRuleIds = (decision as? Decision.Block)?.ruleIds.orEmpty())
        } finally { root.recycle() }
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun physicalDisplay(): Bounds {
        val wm = getSystemService(android.view.WindowManager::class.java)
        val rect = if (android.os.Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds
            else android.graphics.Rect(0, 0, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        return Bounds(rect.left, rect.top, rect.right, rect.bottom)
    }
    private fun hideCovers() {
        if (::overlay.isInitialized) overlay.hide()
        if (::partialOverlays.isInitialized) partialOverlays.hide()
    }
    private fun safeBounds(bounds: Bounds): Bounds {
        val wm = getSystemService(android.view.WindowManager::class.java)
        val screen = if (android.os.Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds
            else android.graphics.Rect(0, 0, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        val insets = if (android.os.Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
            .let { intArrayOf(it.left, it.top, it.right, it.bottom) } else intArrayOf(0, 0, 0, 0)
        val top = maxOf(insets[1], dp(24))
        val bottom = if (android.os.Build.VERSION.SDK_INT >= 30) insets[3] else dp(32)
        val keyboardTop = windows.filter { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD }
            .map { android.graphics.Rect().also(it::getBoundsInScreen).top }.filter { it > screen.top }.minOrNull() ?: screen.bottom
        return Bounds(maxOf(bounds.left, screen.left + insets[0]), maxOf(bounds.top, screen.top + top),
            minOf(bounds.right, screen.right - insets[2]), minOf(bounds.bottom, screen.bottom - bottom, keyboardTop))
    }
    private fun clock() = ClockSample(SystemClock.elapsedRealtime(), Instant.now(), boot)

    override fun onInterrupt() {
        generation.incrementAndGet()
        hideCovers()
        repository.health.value = ServiceHealth(error = "interrupted")
        requestedPackage = null
        interrupted.set(true)
        refresh.trySend(Unit)
    }

    override fun onDestroy() {
        generation.incrementAndGet()
        hideCovers()
        try { diagnostics.close() } catch (_: Exception) { }
        if (receiverRegistered) { unregisterReceiver(screenReceiver); receiverRegistered = false }
        important.cancel(); refresh.cancel(); scope.cancel()
        repository.health.value = ServiceHealth()
        super.onDestroy()
    }

    companion object {
        @Suppress("DEPRECATION") private fun recycle(event: AccessibilityEvent) { event.recycle() }
    }
}
