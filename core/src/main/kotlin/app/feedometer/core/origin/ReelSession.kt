package app.feedometer.core.origin

import app.feedometer.core.model.Screen

enum class ReelOrigin { DM, HOME, REELS_TAB, EXPLORE, PROFILE, EXTERNAL, UNKNOWN }

sealed interface ReelAccess {
    data object Unverified : ReelAccess
    data class Permitted(val origin: ReelOrigin) : ReelAccess {
        val fromDm: Boolean get() = origin == ReelOrigin.DM
    }
    data object Denied : ReelAccess
}

data class ReelObservation(
    val screen: Screen,
    val windowId: Int,
    val elapsedMillis: Long,
    val selectedReelsTab: Boolean = false,
    val pagerAdvanced: Boolean = false,
    val isViewerPagerSource: Boolean = false,
    val hasDmReplyStructure: Boolean = false,
)

/** One selected Reel per verified visit. No content identifiers or DM text are retained. */
class ReelSession(private val ingressTimeoutMillis: Long = 2_000) {
    init { require(ingressTimeoutMillis > 0) }

    private data class Ingress(val origin: ReelOrigin, val at: Long)
    private var ingress: Ingress? = null
    private var lastScreen = Screen.UNKNOWN
    private var viewerWindow: Int? = null
    private var lastElapsed = -1L
    var access: ReelAccess = ReelAccess.Unverified
        private set

    /** Caller must prove the clicked node belongs to a shared-Reel card, not a generic DM tap. */
    fun sharedReelTapped(elapsedMillis: Long) {
        if (lastScreen == Screen.DM_CONVERSATION && elapsedMillis >= lastElapsed) {
            ingress = Ingress(ReelOrigin.DM, elapsedMillis)
        }
    }

    /** Other deliberate origins remain distinct, even in single-Reel mode. */
    fun reelTapped(origin: ReelOrigin, elapsedMillis: Long) {
        val valid = when (origin) {
            ReelOrigin.HOME -> lastScreen == Screen.HOME_FEED
            ReelOrigin.EXPLORE -> lastScreen == Screen.EXPLORE
            ReelOrigin.PROFILE -> lastScreen == Screen.PROFILE
            else -> false
        }
        if (valid && elapsedMillis >= lastElapsed) ingress = Ingress(origin, elapsedMillis)
    }

    fun externalReelIntent(elapsedMillis: Long) {
        if (elapsedMillis >= lastElapsed) ingress = Ingress(ReelOrigin.EXTERNAL, elapsedMillis)
    }

    fun observe(observation: ReelObservation): ReelAccess {
        if (observation.elapsedMillis < lastElapsed) reset()
        lastElapsed = observation.elapsedMillis
        val screen = observation.screen
        val viewer = screen == Screen.REEL_VIEWER || screen == Screen.REELS_TAB
        if (observation.selectedReelsTab || screen == Screen.REELS_TAB) {
            ingress = null
            if (viewerWindow == null) {
                viewerWindow = observation.windowId
                access = ReelAccess.Permitted(ReelOrigin.REELS_TAB)
            } else if (viewerWindow != observation.windowId) {
                viewerWindow = observation.windowId
                access = ReelAccess.Denied
            } else if ((access as? ReelAccess.Permitted)?.origin?.let { it != ReelOrigin.REELS_TAB } == true) {
                access = ReelAccess.Denied
            }
            if (observation.pagerAdvanced && observation.isViewerPagerSource) access = ReelAccess.Denied
        } else if (viewer) {
            if (viewerWindow == null) {
                val candidate = ingress?.takeIf { observation.elapsedMillis - it.at in 0..ingressTimeoutMillis }
                // New conversation cards may omit a click source. The DM-specific
                // reply composer is corroboration only when the last verified
                // destination was a conversation; never a standalone allowance.
                val origin = candidate?.origin ?: ReelOrigin.DM.takeIf {
                    lastScreen == Screen.DM_CONVERSATION && observation.hasDmReplyStructure
                } ?: ReelOrigin.UNKNOWN
                access = ReelAccess.Permitted(origin)
                ingress = null
                viewerWindow = observation.windowId
            } else if (viewerWindow != observation.windowId) {
                // Nested/recreated viewers do not inherit an unproven admission.
                access = ReelAccess.Denied
                viewerWindow = observation.windowId
            }
            if (observation.pagerAdvanced && observation.isViewerPagerSource) access = ReelAccess.Denied
        } else if (screen == Screen.COMMENTS && viewerWindow != null) {
            // A different unverified window must not inherit a Reel exception.
            if (observation.windowId != viewerWindow) access = ReelAccess.Denied
        } else if (screen != Screen.UNKNOWN) {
            viewerWindow = null
            access = ReelAccess.Unverified
            if (screen != lastScreen) ingress = null
        }
        if (screen != Screen.UNKNOWN) lastScreen = screen
        return access
    }

    /** Call on app switch, screen off, interruption or service restart. */
    fun reset() {
        ingress = null
        viewerWindow = null
        lastScreen = Screen.UNKNOWN
        access = ReelAccess.Unverified
        lastElapsed = -1L
    }
}
