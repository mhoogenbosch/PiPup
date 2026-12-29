package nl.rogro82.pipup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/// 1.4.1: the fixes from the review of 1.4.0 that can be checked without a device.
class ReviewFixesTest {
    // requests from a web page

    @Test
    fun aRequestWithAnOriginComesFromAWebPage() {
        assertTrue(PiPupService.fromWebPage(mapOf("origin" to "https://example.com")))
        // a sandboxed frame or a file: page
        assertTrue(PiPupService.fromWebPage(mapOf("origin" to "null")))
    }

    @Test
    fun aControllerSendsNoOrigin() {
        assertFalse(PiPupService.fromWebPage(mapOf("x-ha-pipup-version" to "2.2.0", "host" to "192.0.2.1:7979")))
        assertFalse(PiPupService.fromWebPage(emptyMap()))
        assertFalse(PiPupService.fromWebPage(null))
    }

    // the WHEP page

    @Test
    fun everyPlaceholderIsFilled() {
        assertEquals("a=1;b=2;c=1", PopupView.fillPage("a=__A__;b=__B__;c=__A__", mapOf("__A__" to "1", "__B__" to "2")))
    }

    @Test
    fun aValueWithAPlaceholderInItStaysAsItIs() {
        assertEquals("url=\"http://h/__CREDENTIALS__\", c=\"x\"",
            PopupView.fillPage("url=__URL__, c=__CREDENTIALS__",
                linkedMapOf("__URL__" to "\"http://h/__CREDENTIALS__\"", "__CREDENTIALS__" to "\"x\"")))
    }

    @Test
    fun dollarSignsAndBackslashesInAValueAreLiteral() {
        assertEquals("p=\$1\\/", PopupView.fillPage("p=__URL__", mapOf("__URL__" to "\$1\\/")))
    }

    // the updater's size limit

    @Test
    fun anAnswerUpToTheLimitIsReadWhole() {
        val data = ByteArray(40_000) { (it % 251).toByte() }
        assertArrayEquals(data, UpdateManager.readCapped(data.inputStream(), 40_000))
    }

    @Test
    fun aLongerAnswerIsRefused() {
        assertThrows(Exception::class.java) {
            UpdateManager.readCapped(ByteArray(40_001).inputStream(), 40_000)
        }
    }

    // seek by=

    @Test
    fun aPlusSignSurvivesUrlDecoding() {
        assertEquals(10_000L, MediaSessions.parseOffset(" 10000"))   // ?by=+10000
        assertEquals(10_000L, MediaSessions.parseOffset("+10000"))   // ?by=%2B10000
        assertEquals(10_000L, MediaSessions.parseOffset("10000"))
        assertEquals(-10_000L, MediaSessions.parseOffset("-10000"))
        assertNull(MediaSessions.parseOffset("ten"))
    }

    // permissions/fix?what=next

    @Test
    fun aWorkingScreenOffRouteMakesTheOtherOneUnneeded() {
        assertEquals(listOf(Permissions.KEY_OVERLAY, Permissions.KEY_INSTALL), Permissions.neededKeys(canSleep = true))
        assertEquals(Permissions.FIXABLE_KEYS, Permissions.neededKeys(canSleep = false))
    }

    // the app in front

    @Test
    fun theInvisibleMicrophoneActivityIsNotAnApp() {
        val seen = latestFront(null, listOf(
            ForegroundApp.Front("a.b", null, 10),
            ForegroundApp.Front("nl.rogro82.pipup", "nl.rogro82.pipup.MicrophoneActivity", 20)
        ), "nl.rogro82.pipup")
        assertEquals(ForegroundApp.Seen("a.b", 10), seen)
    }
}
