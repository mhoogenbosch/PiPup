package nl.rogro82.pipup

import org.junit.Assert.assertEquals
import org.junit.Test

/// What a popup plays as it appears (2026-12-07): a redraw in place of a popup with the same id
/// that is already on screen replays no animation and no sound. Found on a treadmill banner sent
/// every 5 s with `animation: fade`: it blinked on every update.
class UpdateInPlaceEntranceTest {

    private val banner = PopupProps(id = "banner", title = "6,9 km/u", animation = "fade",
        sound = "default", tts = "Go", opacity = 0.85f)

    @Test
    fun newWindowAnimatesChimesAndSpeaks() {
        assertEquals(PopupProps.Entrance(animate = true, sound = true, speak = true), banner.entranceAfter(null))
    }

    @Test
    fun newWindowWithoutSoundOrTtsOnlyAnimates() {
        assertEquals(PopupProps.Entrance(animate = true, sound = false, speak = false),
            PopupProps(id = "x", animation = "fade").entranceAfter(null))
    }

    @Test
    fun redrawWithNewContentShowsAtRestSilently() {
        val update = banner.copy(title = "7,0 km/u")
        assertEquals(PopupProps.Entrance(animate = false, sound = false, speak = false), update.entranceAfter(banner))
    }

    @Test
    fun redrawStillSpeaksWhenTheTtsTextChanged() {
        val update = banner.copy(title = "7,0 km/u", tts = "One kilometre")
        assertEquals(PopupProps.Entrance(animate = false, sound = false, speak = true), update.entranceAfter(banner))
    }

    @Test
    fun blankTtsNeverSpeaks() {
        assertEquals(false, banner.copy(tts = " ").entranceAfter(banner.copy(tts = null)).speak)
        assertEquals(false, banner.copy(tts = "").entranceAfter(null).speak)
    }
}
