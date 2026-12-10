package nl.rogro82.pipup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/// 1.1.0-beta.4 (#95): why /media reports nothing that plays, and how far back the app in
/// front is looked up.
class MediaReasonAndLookbackTest {

    // ---------------------------------------------------------------- /media reason

    @Test
    fun noReasonWhileSomethingPlaysOrBuffers() {
        assertNull(mediaReason(listOf("com.spotify.tv.android"), "playing", "com.plexapp.android"))
        assertNull(mediaReason(listOf("com.netflix.ninja"), "buffering", "com.netflix.ninja"))
    }

    @Test
    fun theAppInFrontWithoutASessionIsNamed() {
        // @Ltek's TCL: Plex plays full screen, only Netflix has a (stopped) session
        assertEquals("no_session_in_front",
            mediaReason(listOf("com.netflix.ninja"), "stopped", "com.plexapp.android"))
        assertEquals("no_session_in_front",
            mediaReason(listOf("com.netflix.ninja"), "paused", "com.plexapp.android"))
    }

    @Test
    fun aStoppedSessionOfTheAppInFrontIsStopped() {
        assertEquals("stopped", mediaReason(listOf("com.netflix.ninja"), "stopped", "com.netflix.ninja"))
        assertEquals("stopped", mediaReason(listOf("com.netflix.ninja"), null, "com.netflix.ninja"))
    }

    @Test
    fun withoutUsageAccessOnlyStoppedIsKnown() {
        assertEquals("stopped", mediaReason(listOf("com.netflix.ninja"), "stopped", null))
        assertNull(mediaReason(listOf("com.netflix.ninja"), "paused", null))
    }

    @Test
    fun aPausedSessionOfTheAppInFrontIsAStateNotAnAbsence() {
        assertNull(mediaReason(listOf("com.plexapp.android"), "paused", "com.plexapp.android"))
    }

    // ---------------------------------------------------------------- lookback

    @Test
    fun theFirstLookGoesFarBack() {
        assertEquals(1_000_000_000L - ForegroundApp.FIRST_LOOKBACK_MS, lookbackStart(0L, 1_000_000_000L))
    }

    @Test
    fun laterLooksOverlapAMinute() {
        assertEquals(500_000L - 60_000L, lookbackStart(500_000L, 505_000L))
    }

    @Test
    fun aClockSetBackDoesNotLookIntoTheFuture() {
        // the clock was corrected after a wake: the previous look is "later" than now
        assertEquals(400_000L - 60_000L, lookbackStart(500_000L, 400_000L))
    }

    @Test
    fun anEventRecordedLateWithinTheOverlapStillWins() {
        val own = "nl.rogro82.pipup"
        val launcher = ForegroundApp.Seen("com.google.android.apps.tv.launcherx", 100_000L)
        // Plex came to the front at 101 s, but turned up only after the look at 105 s;
        // the next look (from 105 - 60 s) reads it again
        val events = listOf(
            ForegroundApp.Front("com.google.android.apps.tv.launcherx", "Main", 100_000L),
            ForegroundApp.Front("com.plexapp.android", "Player", 101_000L)
        )
        assertEquals(ForegroundApp.Seen("com.plexapp.android", 101_000L), latestFront(launcher, events, own))
    }

    @Test
    fun rereadingOlderEventsChangesNothing() {
        val own = "nl.rogro82.pipup"
        val plex = ForegroundApp.Seen("com.plexapp.android", 101_000L)
        val events = listOf(
            ForegroundApp.Front("com.google.android.apps.tv.launcherx", "Main", 100_000L),
            ForegroundApp.Front("com.plexapp.android", "Player", 101_000L)
        )
        assertEquals(plex, latestFront(plex, events, own))
    }
}
