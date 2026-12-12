package nl.rogro82.pipup

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/// 1.2.0 (#106): buttons that leave the popup open, and more than three buttons on several rows.
class KeepOpenButtonsTest {

    private val lights = PopupProps.Button("lights", "Lights")
    private val close = PopupProps.Button("close", "Close", keepOpen = false)
    private val gate = PopupProps.Button("gate", "Gate", keepOpen = true)

    @Test
    fun aButtonClosesThePopupByDefault() {
        assertFalse(PopupProps(buttons = listOf(lights)).keepsOpen(lights))
    }

    @Test
    fun buttonsKeepOpenLeavesThePopupOnScreen() {
        assertTrue(PopupProps(buttons = listOf(lights), buttonsKeepOpen = true).keepsOpen(lights))
    }

    @Test
    fun aButtonsOwnKeepOpenWins() {
        val keepOpen = PopupProps(buttons = listOf(close, lights), buttonsKeepOpen = true)
        assertFalse(keepOpen.keepsOpen(close))
        assertTrue(PopupProps(buttons = listOf(gate)).keepsOpen(gate))
    }

    @Test
    fun jsonReadsBothFieldsAndOlderPayloadsStayClassic() {
        val mapper = jacksonObjectMapper()
        val popup = mapper.readValue("""{"buttonsKeepOpen":true,"buttons":[
            {"id":"lights","label":"Lights"},{"id":"close","label":"Close","keepOpen":false}]}""",
            PopupProps::class.java)
        assertTrue(popup.buttonsKeepOpen)
        assertEquals(listOf(lights, close), popup.buttons)
        val classic = mapper.readValue("""{"buttons":[{"id":"lights","label":"Lights"}]}""", PopupProps::class.java)
        assertFalse(classic.keepsOpen(classic.buttons.single()))
    }

    @Test
    fun upToThreeButtonsStayOnOneRow() {
        assertEquals(emptyList<Int>(), buttonRows(0))
        assertEquals(listOf(1), buttonRows(1))
        assertEquals(listOf(3), buttonRows(3))
    }

    @Test
    fun moreButtonsSpreadEvenlyLongerRowsFirst() {
        assertEquals(listOf(2, 2), buttonRows(4))
        assertEquals(listOf(3, 2), buttonRows(5))
        assertEquals(listOf(3, 3), buttonRows(6))
        assertEquals(listOf(3, 2, 2), buttonRows(7))
    }
}
