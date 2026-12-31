package nl.rogro82.pipup

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/// 1.5.0: a video popup opens a broken stream again, and `what=next` stays with the
/// permissions popups need (#94).
class ReconnectTest {

    @Test
    fun waitsLikeTheWhepPage() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 8_000L), (0..4).map { reconnectDelayMs(it, true) })
        assertEquals(8_000L, reconnectDelayMs(MAX_RECONNECTS - 1, true))
    }

    @Test
    fun givesUpInTheEnd() {
        assertNull(reconnectDelayMs(MAX_RECONNECTS, true))
    }

    @Test
    fun givesUpSoonerWithoutAFirstPicture() {
        assertEquals(8_000L, reconnectDelayMs(MAX_FIRST_CONNECTS - 1, false))
        assertNull(reconnectDelayMs(MAX_FIRST_CONNECTS, false))
    }

    @Test
    fun aRefusedLoginIsNeverRepeated() {
        assertEquals(401, rtspStatus("DESCRIBE 401"))
        assertEquals(404, rtspStatus("SETUP 404"))
        assertNull(rtspStatus("failed to connect to /10.0.0.1 (port 554)"))
        assertNull(rtspStatus(null))
        assertTrue(isLoginRefused(401))
        assertTrue(isLoginRefused(403))
        assertFalse(isLoginRefused(404))
        assertFalse(isLoginRefused(null))
    }

    @Test
    fun onlyConnectionErrorsAreRetried() {
        listOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,   // what a broken RTSP connection gives
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
        ).forEach { assertTrue("$it", isStreamConnectionError(it)) }
        listOf(
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED
        ).forEach { assertFalse("$it", isStreamConnectionError(it)) }
    }

    @Test
    fun rtspIsRecognisedInAnyCase() {
        assertTrue(isRtspUri("RTSP://cam/sub"))
        assertTrue(isRtspUri("rtsps://cam/sub"))
        assertFalse(isRtspUri("http://cam/rtsp://"))
    }

    @Test
    fun nextNeverLandsInAnOptionalScreen() {
        listOf(true, false).forEach { canSleep ->
            val needed = Permissions.neededKeys(canSleep)
            assertFalse(Permissions.KEY_USAGE in needed)
            assertFalse(Permissions.KEY_MEDIA in needed)
        }
    }

    @Test
    fun everyFixableGrantHasAnAdbCommand() {
        (Permissions.FIXABLE_KEYS + Permissions.KEY_NOTIFICATIONS).forEach {
            assertTrue(it, Permissions.adbCommand(it).startsWith("adb shell "))
        }
    }

    /// 1.5.1 (#126): without --user 0 appops takes the profile on screen, and a grant given
    /// while a kids profile is in front would not reach the app.
    @Test
    fun appOpsAreGrantedToTheMainUser() {
        listOf(
            Permissions.KEY_OVERLAY, Permissions.KEY_INSTALL,
            Permissions.KEY_AUTO_START, Permissions.KEY_USAGE
        ).forEach {
            assertTrue(it, "appops set --user 0 " in Permissions.adbCommand(it))
        }
        assertTrue("settings put --user 0 " in Permissions.adbCommand(Permissions.KEY_ACCESSIBILITY))
    }

    /// ha-pipup compares this literally; changing it shows every user a repair.
    @Test
    fun stateSourceIsFixed() {
        assertEquals("mhoogenbosch/PiPup", PiPupService.APP_SOURCE)
    }
}
