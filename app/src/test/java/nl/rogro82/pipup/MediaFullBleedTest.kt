package nl.rogro82.pipup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFullBleedTest {
    @Test
    fun fullBleedIsOffByDefault() {
        assertFalse(PopupProps().mediaFullBleed)
    }

    @Test
    fun inlineButtonsAreOffByDefault() {
        assertFalse(PopupProps().buttonsInline)
    }

    // #105: a media-only popup rounds all four corners of its full-bleed frame
    private val video = PopupProps.Media.Video(uri = "rtsp://cam")

    @Test
    fun mediaWithoutTextIconOrButtonsHasNothingBelow() {
        assertTrue(PopupProps(media = video, mediaFullBleed = true).nothingBelowMedia)
        assertTrue(PopupProps(media = video, title = "", message = "").nothingBelowMedia)
    }

    @Test
    fun anyTextIconOrButtonSitsBelowTheMedia() {
        assertFalse(PopupProps(media = video, title = "Voordeur").nothingBelowMedia)
        assertFalse(PopupProps(media = video, message = "Beweging").nothingBelowMedia)
        assertFalse(PopupProps(media = video, icon = "https://x/i.png").nothingBelowMedia)
        assertFalse(PopupProps(media = video, buttons = listOf(PopupProps.Button("open", "Open"))).nothingBelowMedia)
    }

    @Test
    fun noMediaIsNeverMediaOnly() {
        assertFalse(PopupProps().nothingBelowMedia)
    }
}
