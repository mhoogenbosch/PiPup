package nl.rogro82.pipup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/// 1.4.0 (#115): the start popup behind PiPup's icon.
class LauncherPopupTest {

    private val main = "android.intent.action.MAIN"
    private val tv = setOf("android.intent.category.LEANBACK_LAUNCHER")
    private val phone = setOf("android.intent.category.LAUNCHER")
    private val activity = "nl.rogro82.pipup.MainActivity"

    @Test
    fun aTapOnTheIconIsRecognisedOnTvAndPhoneLaunchers() {
        assertTrue(LauncherPopup.isIconTap(main, tv, activity))
        assertTrue(LauncherPopup.isIconTap(main, phone, activity))
    }

    @Test
    fun everythingElseOpensTheStatusScreen() {
        // am start -n (install.sh, ha-pipup), the service notification, a Fix button
        assertFalse(LauncherPopup.isIconTap(null, null, activity))
        assertFalse(LauncherPopup.isIconTap(main, null, activity))
        assertFalse(LauncherPopup.isIconTap(PiPupService.ACTION_CONFIRM_INSTALL, null, activity))
    }

    @Test
    fun theSettingsEntryOpensTheStatusScreen() {
        assertFalse(LauncherPopup.isIconTap(main, tv, LauncherPopup.SETTINGS_ALIAS))
    }

    @Test
    fun aPopupKeepsItsIdAndGetsOneWhenItHasNone() {
        assertEquals("dash", LauncherPopup.parse("""{"id":"dash","title":"x"}""".toByteArray()).id)
        assertEquals(LauncherPopup.DEFAULT_ID, LauncherPopup.parse("""{"title":"x"}""".toByteArray()).id)
        assertEquals(LauncherPopup.DEFAULT_ID, LauncherPopup.parse("""{"id":"","title":"x"}""".toByteArray()).id)
    }

    @Test
    fun aWebDashboardIsAccepted() {
        val popup = LauncherPopup.parse(
            """{"duration":0,"fullscreen":true,"media":{"web":{"uri":"https://ha.example/d","width":1280,"height":720}}}""".toByteArray())
        assertTrue(popup.media is PopupProps.Media.Web)
        assertTrue(popup.indefinite)
    }

    @Test
    fun aPopupThatShowsNothingAndBrokenJsonAreRefused() {
        assertThrows(IllegalArgumentException::class.java) { LauncherPopup.parse("{}".toByteArray()) }
        assertThrows(Exception::class.java) { LauncherPopup.parse("{nope".toByteArray()) }
        assertThrows(Exception::class.java) { LauncherPopup.parse(ByteArray(0)) }
    }
}
