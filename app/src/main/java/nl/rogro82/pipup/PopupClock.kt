package nl.rogro82.pipup

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/// A clock in a popup's title or message (1.1.0): `{clock}` shows a running time that the app
/// advances itself every second, so a banner updated every few seconds still shows each second.
///
/// The sender stays in charge: every update brings the time (`seconds`) and whether the clock
/// runs (`running`). Between updates the app counts on, but never more than `maxAhead` seconds
/// past the last reported time: when the updates stop (the sender stopped, the network or the
/// sender is gone) the clock stops by itself instead of running on. `running: false` stops it at
/// once at `seconds`.
///
/// Pure arithmetic on a monotonic millisecond clock (SystemClock.elapsedRealtime on the device),
/// so it is unit-tested without Android.
object PopupClock {

    const val PLACEHOLDER = "{clock}"
    const val DEFAULT_MAX_AHEAD = 6
    const val MAX_MAX_AHEAD = 60

    /// Where the clock stands: [value] seconds at [anchorAt] ms; while [running] it adds one per
    /// second after that, up to [limit] (last reported time + maxAhead).
    data class State(val value: Long, val anchorAt: Long, val running: Boolean, val limit: Long)

    /// The time shown at [now].
    fun valueAt(state: State, now: Long): Long {
        if (!state.running) return state.value
        val counted = state.value + max(0L, now - state.anchorAt) / 1000
        return min(counted, state.limit)
    }

    /// Whether the clock still counts at [now] (running and below its limit).
    fun ticking(state: State, now: Long): Boolean =
        state.running && state.value + max(0L, now - state.anchorAt) / 1000 < state.limit

    /// Milliseconds from [now] until the shown time next changes, or null when it no longer will.
    fun nextTickIn(state: State, now: Long): Long? {
        if (!ticking(state, now)) return null
        val sinceAnchor = max(0L, now - state.anchorAt)
        return 1000 - sinceAnchor % 1000
    }

    /// The state after an update [clock] arrives at [now], given the state on screen ([previous]).
    ///
    /// A running clock that is still counting and within one second of the reported time keeps
    /// its own rhythm (only its limit moves up), so the shown time never steps back or skips a
    /// second because an update took a little longer to arrive. Anything else starts again at the
    /// reported time: a clock that was stopped, had reached its limit, or was further off.
    fun update(previous: State?, clock: PopupProps.Clock, now: Long): State {
        val reported = max(0L, clock.seconds)
        val ahead = clock.maxAhead.coerceIn(0, MAX_MAX_AHEAD)
        val limit = reported + ahead
        if (!clock.running) return State(reported, now, running = false, limit = reported)
        if (previous != null && ticking(previous, now) && abs(valueAt(previous, now) - reported) <= 1) {
            return previous.copy(limit = max(limit, valueAt(previous, now)))
        }
        return State(reported, now, running = true, limit = limit)
    }

    /// `m:ss` below an hour, `h:mm:ss` from an hour.
    fun format(seconds: Long): String {
        val s = max(0L, seconds)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        // Locale.ROOT: ASCII digits whatever the TV's language
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.ROOT, "%d:%02d", m, sec)
    }

    /// [text] with every `{clock}` replaced by [seconds].
    fun render(text: String, seconds: Long): String = text.replace(PLACEHOLDER, format(seconds))
}
