package nl.rogro82.pipup

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/// #102: which session /media and /media/art report, and a volume level the TV ignored.
class MediaReportAndVolumeTest {

    private val none = PlaybackState.STATE_NONE
    private val stopped = PlaybackState.STATE_STOPPED
    private val paused = PlaybackState.STATE_PAUSED
    private val playing = PlaybackState.STATE_PLAYING
    private val buffering = PlaybackState.STATE_BUFFERING
    private val connecting = PlaybackState.STATE_CONNECTING

    private fun s(pkg: String, state: Int?, title: Boolean = true) = SessionInfo(pkg, state, title)

    // ---------------------------------------------------------------- report target

    @Test
    fun issue102EmptyJellyfinSessionIsNotReportedWhileLazyMediaIsInFront() {
        // @Ltek's TV: Jellyfin kept an empty session after its playback ended, LazyMedia played
        // in front without one
        val sessions = listOf(s("org.jellyfin.androidtv", none, title = false))
        assertNull(reportTarget(sessions, "com.lazymedia.tv"))
        assertEquals("no_session_in_front", noSessionReason(sessions.isNotEmpty(), "com.lazymedia.tv"))
    }

    @Test
    fun aPlayingSessionWinsFromAnyApp() {
        val sessions = listOf(s("a", paused), s("spotify", playing))
        assertEquals(1, reportTarget(sessions, "a"))
        assertEquals(1, reportTarget(sessions, "other.in.front"))
        assertEquals(1, reportTarget(sessions, null))
    }

    @Test
    fun bufferingAndConnectingCountAsPlaying() {
        assertEquals(1, reportTarget(listOf(s("a", paused), s("b", buffering)), "a"))
        assertEquals(1, reportTarget(listOf(s("a", paused), s("b", connecting)), "a"))
    }

    @Test
    fun theFirstActiveSessionWinsInAndroidsOrder() {
        assertEquals(0, reportTarget(listOf(s("a", playing), s("b", playing)), null))
    }

    @Test
    fun theAppInFrontGetsItsOwnSessionInAnyState() {
        val front = "front"
        assertEquals(1, reportTarget(listOf(s("other", paused), s(front, paused)), front))
        assertEquals(1, reportTarget(listOf(s("other", paused), s(front, stopped)), front))
        // even an empty one: it is the app in front's own
        assertEquals(1, reportTarget(listOf(s("other", paused), s(front, none, title = false)), front))
    }

    @Test
    fun anotherAppsPausedSessionIsNotReportedWhenTheAppInFrontIsKnown() {
        assertNull(reportTarget(listOf(s("spotify", paused)), "launcher"))
    }

    @Test
    fun withoutTheAppInFrontPausedComesBeforeStopped() {
        assertEquals(1, reportTarget(listOf(s("a", stopped), s("b", paused)), null))
    }

    @Test
    fun withoutTheAppInFrontAStoppedSessionWithATitleIsReported() {
        assertEquals(1, reportTarget(listOf(s("a", none, title = false), s("b", stopped)), null))
    }

    @Test
    fun withoutTheAppInFrontAnEmptySessionIsNeverReported() {
        assertNull(reportTarget(listOf(s("jellyfin", none, title = false)), null))
        assertNull(reportTarget(listOf(s("a", stopped, title = false), s("b", null, title = false)), null))
        assertNull(reportTarget(listOf(s("a", PlaybackState.STATE_ERROR, title = false)), null))
    }

    @Test
    fun noSessionsAtAllIsNothing() {
        assertNull(reportTarget(emptyList(), null))
        assertNull(reportTarget(emptyList(), "front"))
    }

    // ---------------------------------------------------------------- no-session reason

    @Test
    fun noSessionAtAllStaysNoSession() {
        assertEquals("no_session", noSessionReason(anySession = false, foreground = null))
        assertEquals("no_session", noSessionReason(anySession = false, foreground = "front"))
    }

    @Test
    fun onlyEmptySessionsWithoutUsageAccessIsNoSession() {
        assertEquals("no_session", noSessionReason(anySession = true, foreground = null))
    }

    @Test
    fun sessionsOfOtherAppsWithTheAppInFrontKnownIsNoSessionInFront() {
        assertEquals("no_session_in_front", noSessionReason(anySession = true, foreground = "front"))
    }

    // ---------------------------------------------------------------- volume level ignored

    @Test
    fun aLevelThatDidNotMoveIsIgnored() {
        // a full-volume HDMI-CEC device keeps the index at its maximum
        assertTrue(levelIgnored(before = 15, target = 3, after = 15))
        assertTrue(levelIgnored(before = 0, target = 8, after = 0))
    }

    @Test
    fun aLevelThatTookIsNotIgnored() {
        assertFalse(levelIgnored(before = 15, target = 3, after = 3))
    }

    @Test
    fun aLevelThatTookPartlyIsNotIgnored() {
        // e.g. capped by the safe media volume: it moved, so the level works
        assertFalse(levelIgnored(before = 2, target = 15, after = 10))
    }

    @Test
    fun theSameLevelAgainIsNotIgnored() {
        assertFalse(levelIgnored(before = 7, target = 7, after = 7))
    }

    @Test
    fun theIgnoredMessageIsTheDocumentedOne() {
        assertEquals("the TV ignored the level: on this device the volume goes to the TV over HDMI-CEC; " +
            "use step=up|down or mute", TvControl.VOLUME_IGNORED_MESSAGE)
    }
}
