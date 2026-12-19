package app.feedometer.core

import app.feedometer.core.model.Screen
import app.feedometer.core.origin.*
import org.junit.Assert.*
import org.junit.Test

class ReelSessionTest {
    @Test fun `new DM viewer reply structure corroborates immediately preceding conversation`() {
        val session = ReelSession()
        session.observe(ReelObservation(Screen.DM_CONVERSATION, 1, 100))
        assertEquals(ReelAccess.Permitted(ReelOrigin.DM), session.observe(ReelObservation(Screen.REEL_VIEWER, 2, 200, hasDmReplyStructure = true)))
    }

    @Test fun `DM reply structure alone cannot grant DM origin`() {
        for (screen in listOf(Screen.HOME_FEED, Screen.DM_INBOX, Screen.PROFILE, Screen.EXPLORE, Screen.UNKNOWN)) {
            val session = ReelSession()
            session.observe(ReelObservation(screen, 1, 100))
            assertEquals(ReelAccess.Permitted(ReelOrigin.UNKNOWN), session.observe(ReelObservation(Screen.REEL_VIEWER, 2, 200, hasDmReplyStructure = true)))
        }
    }

    @Test fun `Reels tab beats conversation and reply composer evidence`() {
        val session = ReelSession()
        session.observe(ReelObservation(Screen.DM_CONVERSATION, 1, 100))
        assertEquals(ReelAccess.Permitted(ReelOrigin.REELS_TAB), session.observe(ReelObservation(Screen.REEL_VIEWER, 2, 200, selectedReelsTab = true, hasDmReplyStructure = true)))
    }

    @Test fun `corroborated DM viewer still rejects next Reel and keeps denial latched`() {
        val session = ReelSession()
        session.observe(ReelObservation(Screen.DM_CONVERSATION, 1, 100))
        session.observe(ReelObservation(Screen.REEL_VIEWER, 2, 200, hasDmReplyStructure = true))
        assertEquals(ReelAccess.Denied, session.observe(ReelObservation(Screen.REEL_VIEWER, 2, 300, pagerAdvanced = true, isViewerPagerSource = true, hasDmReplyStructure = true)))
        assertEquals(ReelAccess.Denied, session.observe(ReelObservation(Screen.REEL_VIEWER, 2, 400, hasDmReplyStructure = true)))
    }
    private fun ReelSession.see(screen: Screen, time: Long, window: Int = 1, tab: Boolean = false, advance: Boolean = false, pager: Boolean = false) =
        observe(ReelObservation(screen, window, time, tab, advance, pager))

    private fun dmSession(): ReelSession = ReelSession().apply {
        see(Screen.DM_CONVERSATION, 100)
        sharedReelTapped(200)
        see(Screen.REEL_VIEWER, 300, 2)
    }

    @Test fun `DM inbox alone never arms exception`() {
        val s = ReelSession()
        s.see(Screen.DM_INBOX, 100)
        s.sharedReelTapped(200)
        assertEquals(ReelAccess.Permitted(ReelOrigin.UNKNOWN), s.see(Screen.REEL_VIEWER, 300))
    }

    @Test fun `conversation without shared reel tap is not sufficient`() {
        val s = ReelSession()
        s.see(Screen.DM_CONVERSATION, 100)
        assertEquals(ReelAccess.Permitted(ReelOrigin.UNKNOWN), s.see(Screen.REEL_VIEWER, 300))
    }

    @Test fun `verified DM tap allows one viewer`() {
        assertEquals(ReelAccess.Permitted(ReelOrigin.DM), dmSession().access)
    }

    @Test fun `repeated observation is not another reel`() {
        val s = dmSession()
        repeat(20) { assertEquals(ReelAccess.Permitted(ReelOrigin.DM), s.see(Screen.REEL_VIEWER, 400 + it.toLong(), 2)) }
    }

    @Test fun `comments and comments scrolling preserve same viewer`() {
        val s = dmSession()
        assertEquals(ReelAccess.Permitted(ReelOrigin.DM), s.see(Screen.COMMENTS, 500, 2, advance = true))
        assertEquals(ReelAccess.Permitted(ReelOrigin.DM), s.see(Screen.REEL_VIEWER, 600, 2))
    }

    @Test fun `nonpager scroll in reel controls cannot revoke entry`() {
        assertEquals(ReelAccess.Permitted(ReelOrigin.DM), dmSession().see(Screen.REEL_VIEWER, 400, 2, advance = true))
    }

    @Test fun `next reel denied and missing tree cannot grant first reel again`() {
        val s = dmSession()
        assertEquals(ReelAccess.Denied, s.see(Screen.REEL_VIEWER, 400, 2, advance = true, pager = true))
        assertEquals(ReelAccess.Denied, s.see(Screen.UNKNOWN, 500, 2))
        assertEquals(ReelAccess.Denied, s.see(Screen.REEL_VIEWER, 600, 2))
    }

    @Test fun `Reels tab cannot inherit DM ingress`() {
        val s = ReelSession()
        s.see(Screen.DM_CONVERSATION, 100)
        s.sharedReelTapped(200)
        assertEquals(ReelAccess.Permitted(ReelOrigin.REELS_TAB), s.see(Screen.REEL_VIEWER, 300, tab = true))
    }

    @Test fun `expired DM ingress rejected`() {
        val s = ReelSession()
        s.see(Screen.DM_CONVERSATION, 100)
        s.sharedReelTapped(200)
        assertEquals(ReelAccess.Permitted(ReelOrigin.UNKNOWN), s.see(Screen.REEL_VIEWER, 2_201))
    }

    @Test fun `ingress timeout boundary remains valid`() {
        val s = ReelSession()
        s.see(Screen.DM_CONVERSATION, 100)
        s.sharedReelTapped(200)
        assertEquals(ReelAccess.Permitted(ReelOrigin.DM), s.see(Screen.REEL_VIEWER, 2_200))
    }

    @Test fun `safe exit consumes DM grant and needs new tap`() {
        val s = dmSession()
        s.see(Screen.DM_CONVERSATION, 400)
        assertEquals(ReelAccess.Permitted(ReelOrigin.UNKNOWN), s.see(Screen.REEL_VIEWER, 500, 2))
        s.see(Screen.DM_CONVERSATION, 600)
        s.sharedReelTapped(700)
        assertEquals(ReelAccess.Permitted(ReelOrigin.DM), s.see(Screen.REEL_VIEWER, 800, 2))
    }

    @Test fun `nested viewer cannot inherit exemption`() {
        assertEquals(ReelAccess.Denied, dmSession().see(Screen.REEL_VIEWER, 500, 3))
    }

    @Test fun `unknown cannot reset denial before comments`() {
        val s = dmSession()
        s.see(Screen.REELS_TAB, 400, 2)
        s.see(Screen.UNKNOWN, 500, 2)
        assertEquals(ReelAccess.Denied, s.see(Screen.COMMENTS, 600, 2))
    }

    @Test fun `comments in foreign window do not carry permission`() {
        assertEquals(ReelAccess.Denied, dmSession().see(Screen.COMMENTS, 500, 3))
    }

    @Test fun `reset or elapsed rollback never restores permission`() {
        val s = dmSession()
        s.reset()
        assertEquals(ReelAccess.Permitted(ReelOrigin.UNKNOWN), s.see(Screen.REEL_VIEWER, 500, 2))
        assertEquals(ReelAccess.Permitted(ReelOrigin.UNKNOWN), dmSession().see(Screen.REEL_VIEWER, 1, 2))
    }

    @Test fun `profile home explore origins remain distinguishable`() {
        for ((screen, origin) in listOf(Screen.PROFILE to ReelOrigin.PROFILE, Screen.HOME_FEED to ReelOrigin.HOME, Screen.EXPLORE to ReelOrigin.EXPLORE)) {
            val s = ReelSession()
            s.see(screen, 100)
            s.reelTapped(origin, 200)
            assertEquals(ReelAccess.Permitted(origin), s.see(Screen.REEL_VIEWER, 300))
        }
    }

    @Test fun `external origin is explicit not DM`() {
        val s = ReelSession()
        s.externalReelIntent(100)
        assertEquals(ReelAccess.Permitted(ReelOrigin.EXTERNAL), s.see(Screen.REEL_VIEWER, 200))
    }

    @Test fun `wrong source cannot arm profile admission`() {
        val s = ReelSession()
        s.see(Screen.HOME_FEED, 100)
        s.reelTapped(ReelOrigin.PROFILE, 200)
        assertEquals(ReelAccess.Permitted(ReelOrigin.UNKNOWN), s.see(Screen.REEL_VIEWER, 300))
    }

    @Test fun `single Reel from tab stays admitted until pager moves`() {
        val s = ReelSession()
        assertEquals(ReelAccess.Permitted(ReelOrigin.REELS_TAB), s.see(Screen.REELS_TAB, 100))
        assertEquals(ReelAccess.Permitted(ReelOrigin.REELS_TAB), s.see(Screen.REEL_VIEWER, 200, tab = true))
        assertEquals(ReelAccess.Denied, s.see(Screen.REEL_VIEWER, 300, tab = true, advance = true, pager = true))
        assertEquals(ReelAccess.Denied, s.see(Screen.REEL_VIEWER, 400, tab = true))
    }
}
