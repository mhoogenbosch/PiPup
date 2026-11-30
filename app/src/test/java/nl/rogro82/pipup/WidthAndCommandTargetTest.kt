package nl.rogro82.pipup

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/// 1.1.0-beta.3: a fixed popup width (#101) and which session a command without
/// `package` is for (#95).
class WidthAndCommandTargetTest {

    // ---------------------------------------------------------------- width (#101)

    @Test
    fun widthIsUsedWhenSet() {
        assertEquals(400, fixedPopupWidth(400, coversScreen = false))
    }

    @Test
    fun noWidthOrZeroWrapsTheContent() {
        assertNull(fixedPopupWidth(null, coversScreen = false))
        assertNull(fixedPopupWidth(0, coversScreen = false))
        assertNull(fixedPopupWidth(-5, coversScreen = false))
    }

    @Test
    fun fullScreenKeepsTheWholeDisplay() {
        assertNull(fixedPopupWidth(400, coversScreen = true))
    }

    @Test
    fun widthIsClampedToWhatATvShows() {
        assertEquals(MIN_POPUP_WIDTH, fixedPopupWidth(10, coversScreen = false))
        assertEquals(MAX_POPUP_WIDTH, fixedPopupWidth(99999, coversScreen = false))
    }

    // ---------------------------------------------------------------- command target (#95)

    private val playing = PlaybackState.STATE_PLAYING
    private val paused = PlaybackState.STATE_PAUSED
    private val stopped = PlaybackState.STATE_STOPPED

    @Test
    fun aPlayingSessionWinsWhateverIsInFront() {
        val states = listOf("tv.app" to stopped, "com.spotify.tv.android" to playing)
        assertEquals(1, commandTarget(states, foreground = "com.google.android.tvlauncher"))
    }

    @Test
    fun aBufferingSessionCountsAsActive() {
        val states = listOf("a" to stopped, "b" to PlaybackState.STATE_BUFFERING)
        assertEquals(1, commandTarget(states, foreground = null))
    }

    @Test
    fun aStoppedSessionOfAnotherAppIsNeverTheTarget() {
        // the SHIELD: Plex in front publishes no session, another app's stopped one exists
        val states = listOf("com.nvidia.something" to stopped)
        assertNull(commandTarget(states, foreground = "com.plexapp.android"))
        assertNull(commandTarget(states, foreground = null))
    }

    @Test
    fun aPausedSessionOfTheAppInFrontIsTheTarget() {
        val states = listOf("other" to paused, "com.plexapp.android" to paused)
        assertEquals(1, commandTarget(states, foreground = "com.plexapp.android"))
    }

    @Test
    fun aPausedSessionOfAnAppNotInFrontIsNotTheTarget() {
        val states = listOf("other" to paused)
        assertNull(commandTarget(states, foreground = "com.plexapp.android"))
    }

    @Test
    fun withoutTheAppInFrontAnyPausedSessionIsTheTarget() {
        val states = listOf("a" to stopped, "b" to paused)
        assertEquals(1, commandTarget(states, foreground = null))
    }

    @Test
    fun noSessionsNoTarget() {
        assertNull(commandTarget(emptyList(), foreground = null))
    }
}
