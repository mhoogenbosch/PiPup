package nl.rogro82.pipup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/// `{clock}` (1.1.0): the device counts on between updates, but only while the sender says the
/// clock runs and never more than maxAhead seconds past the last reported time.
class PopupClockTest {

    private fun running(seconds: Long, maxAhead: Int = 6) = PopupProps.Clock(seconds, running = true, maxAhead = maxAhead)

    @Test
    fun countsOneSecondPerSecondFromTheReportedTime() {
        val s = PopupClock.update(null, running(3654), now = 10_000)
        assertEquals(3654, PopupClock.valueAt(s, 10_000))
        assertEquals(3654, PopupClock.valueAt(s, 10_999))
        assertEquals(3655, PopupClock.valueAt(s, 11_000))
        assertEquals(3659, PopupClock.valueAt(s, 15_400))
    }

    @Test
    fun stopsAtMaxAheadWhenUpdatesStop() {
        // HA gone, Wi-Fi gone, or the sender stopped: never more than 6 s past the last report
        val s = PopupClock.update(null, running(100), now = 0)
        assertEquals(106, PopupClock.valueAt(s, 6_000))
        assertEquals(106, PopupClock.valueAt(s, 600_000))
        assertFalse(PopupClock.ticking(s, 6_000))
        assertNull(PopupClock.nextTickIn(s, 6_000))
    }

    @Test
    fun notRunningShowsTheReportedTimeAndStopsAtOnce() {
        val before = PopupClock.update(null, running(100), now = 0)
        // treadmill stopped at 3.4 s; the device had already shown 103
        val stopped = PopupClock.update(before, PopupProps.Clock(103, running = false), now = 3_400)
        assertEquals(103, PopupClock.valueAt(stopped, 3_400))
        assertEquals(103, PopupClock.valueAt(stopped, 60_000))
        assertNull(PopupClock.nextTickIn(stopped, 3_400))
    }

    @Test
    fun aLateUpdateKeepsTheRhythmAndMovesTheLimit() {
        val s = PopupClock.update(null, running(100), now = 0)
        // the next report says 105 but arrives at 5.3 s, when the device shows 105
        val u = PopupClock.update(s, running(105), now = 5_300)
        assertEquals(s.anchorAt, u.anchorAt)       // same rhythm: no second skipped or repeated
        assertEquals(111, u.limit)
        assertEquals(106, PopupClock.valueAt(u, 6_000))
        assertEquals(110, PopupClock.valueAt(u, 10_000))
        assertEquals(111, PopupClock.valueAt(u, 30_000))
    }

    @Test
    fun aReportOneBehindNeverStepsTheShownTimeBack() {
        val s = PopupClock.update(null, running(100), now = 0)
        val u = PopupClock.update(s, running(104), now = 5_100)   // device shows 105
        assertEquals(105, PopupClock.valueAt(u, 5_100))
    }

    @Test
    fun aReportFurtherOffStartsAgainAtTheReportedTime() {
        val s = PopupClock.update(null, running(100), now = 0)
        val u = PopupClock.update(s, running(140), now = 5_000)
        assertEquals(140, PopupClock.valueAt(u, 5_000))
        assertEquals(5_000, u.anchorAt)
    }

    @Test
    fun aClockThatReachedItsLimitStartsAgainInsteadOfJumping() {
        // stopped counting at 106 after 6 s without updates; a report of 106 a minute later must
        // not jump to 106 + 54 s of old rhythm: it counts on from 106
        val s = PopupClock.update(null, running(100), now = 0)
        val u = PopupClock.update(s, running(106), now = 60_000)
        assertEquals(106, PopupClock.valueAt(u, 60_000))
        assertEquals(107, PopupClock.valueAt(u, 61_000))
    }

    @Test
    fun aStoppedClockStartsAgainWhenRunningReturns() {
        val stopped = PopupClock.update(null, PopupProps.Clock(200, running = false), now = 0)
        val u = PopupClock.update(stopped, running(200), now = 30_000)
        assertEquals(200, PopupClock.valueAt(u, 30_000))
        assertEquals(201, PopupClock.valueAt(u, 31_000))
    }

    @Test
    fun maxAheadZeroNeverCountsPastTheReport() {
        val s = PopupClock.update(null, running(50, maxAhead = 0), now = 0)
        assertEquals(50, PopupClock.valueAt(s, 9_000))
        assertFalse(PopupClock.ticking(s, 0))
    }

    @Test
    fun maxAheadIsCappedAtSixty() {
        val s = PopupClock.update(null, running(0, maxAhead = 3600), now = 0)
        assertEquals(60, PopupClock.valueAt(s, 3_600_000))
    }

    @Test
    fun negativeSecondsCountFromZero() {
        assertEquals(0, PopupClock.valueAt(PopupClock.update(null, running(-5), now = 0), 0))
    }

    @Test
    fun nextTickFallsOnTheNextWholeSecond() {
        val s = PopupClock.update(null, running(10), now = 1_000)
        assertEquals(1000L, PopupClock.nextTickIn(s, 1_000))
        assertEquals(250L, PopupClock.nextTickIn(s, 2_750))
        assertTrue(PopupClock.ticking(s, 6_999))
        assertNull(PopupClock.nextTickIn(s, 7_000))
    }

    @Test
    fun formatsMinutesAndHours() {
        assertEquals("0:00", PopupClock.format(0))
        assertEquals("9:05", PopupClock.format(545))
        assertEquals("59:59", PopupClock.format(3599))
        assertEquals("1:00:54", PopupClock.format(3654))
    }

    @Test
    fun rendersEveryPlaceholder() {
        assertEquals("🏃 1:00:54 · 7,0 km/u", PopupClock.render("🏃 {clock} · 7,0 km/u", 3654))
        assertEquals("no clock here", PopupClock.render("no clock here", 3654))
    }

    @Test
    fun aClockOnlyChangeIsTheSameContent() {
        val a = PopupProps(id = "b", title = "{clock}", clock = running(100))
        assertTrue(a.sameContent(a.copy(clock = running(105))))
        assertFalse(a.sameContent(a.copy(message = "7,1 km")))
    }
}
