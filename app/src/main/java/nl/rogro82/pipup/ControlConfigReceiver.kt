package nl.rogro82.pipup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/// Sets the apps PiPup may press buttons in (0.32.0, #83). Only reachable over adb:
/// the manifest guards this receiver with WRITE_SECURE_SETTINGS, which the adb shell holds
/// and ordinary apps do not. That is the same level of access it takes to switch the
/// control service on, so the list cannot be widened from the LAN.
///
///     adb shell am broadcast -f 0x20 -n nl.rogro82.pipup/.ControlConfigReceiver \
///         -a nl.rogro82.pipup.SET_CLICK_PACKAGES --es packages "com.plexapp.android"
///
/// `--es packages ""` clears the list; without the extra the list is only reported. The
/// broadcast result is `result=1, data="<the list now, comma-separated>"`.
///
/// The same door sets the token that switches `GET /screen.jpg` on (0.33.0, #89):
///
///     adb shell am broadcast -f 0x20 -n nl.rogro82.pipup/.ControlConfigReceiver \
///         -a nl.rogro82.pipup.SET_SCREEN_TOKEN --es token "<16-128 of A-Z a-z 0-9 _ ->"
///
/// `--es token ""` switches it off; without the extra the state is only reported. The result
/// is `data="on"`, `"off"` or `"invalid"` (not a valid token, nothing changed); never the token.
///
/// WebView microphone capture is opt-in and limited to explicitly listed HTTPS origins:
///
///     adb shell pm grant nl.rogro82.pipup android.permission.RECORD_AUDIO
///     adb shell am broadcast -f 0x20 -n nl.rogro82.pipup/.ControlConfigReceiver \\
///         -a nl.rogro82.pipup.SET_WEB_MICROPHONE_ORIGINS \\
///         --es origins "https://ha.example.com:8123"
///
/// `--es origins ""` clears the allowlist. Without the extra, the configured list is reported.
///
/// TV state push (#119): the system properties and settings keys whose values `/state` shows
/// and pushes. `/state` has no login, so what it shows is chosen here and not over HTTP:
///
///     adb shell am broadcast -f 0x20 -n nl.rogro82.pipup/.ControlConfigReceiver \
///         -a nl.rogro82.pipup.SET_WATCH --es keys "prop:sys.tcl.inputid,system:recent_play_channel_id"
///
/// `--es keys ""` clears the list; without the extra it is only reported. The result is
/// `data="<the list now>"`, or `"invalid"` when an entry is wrong (nothing changed).
class ControlConfigReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SET_SCREEN_TOKEN) {
            var valid = true
            if (intent.hasExtra(EXTRA_TOKEN)) {
                valid = ScreenShots.setToken(context, intent.getStringExtra(EXTRA_TOKEN))
                Log.i(LOG_TAG, if (!valid) "screenshot token refused: not 16-128 of A-Z a-z 0-9 _ -"
                    else "screenshot ${if (ScreenShots.enabled(context)) "on" else "off"}")
            }
            if (isOrderedBroadcast) {
                resultCode = 1
                resultData = when {
                    !valid -> "invalid"
                    ScreenShots.enabled(context) -> "on"
                    else -> "off"
                }
            }
            return
        }
        if (intent.action == ACTION_SET_WEB_MICROPHONE_ORIGINS) {
            val configured = if (intent.hasExtra(EXTRA_ORIGINS)) {
                val given = intent.getStringExtra(EXTRA_ORIGINS)
                val accepted = WebMicrophonePolicy.set(context, given)
                val rejected = given.orEmpty().split(',', ';', '\n', '\t', ' ')
                    .map { it.trim() }.filter { it.isNotEmpty() && WebMicrophonePolicy.normalizeOrigin(it) == null }
                Log.i(LOG_TAG, "web microphone origins set to $accepted" +
                    if (rejected.isNotEmpty()) " (ignored invalid HTTPS origins: $rejected)" else "")
                accepted
            } else WebMicrophonePolicy.origins(context)
            if (isOrderedBroadcast) {
                resultCode = 1
                resultData = configured.joinToString(",")
            }
            return
        }
        if (intent.action == ACTION_SET_WATCH) {
            val valid = !intent.hasExtra(EXTRA_KEYS) || Watch.set(context, intent.getStringExtra(EXTRA_KEYS))
            val now = Watch.stored(context).joinToString(",") { it.id }
            Log.i(LOG_TAG, if (valid) "watch list: $now" else "watch list refused, still: $now")
            if (isOrderedBroadcast) {
                resultCode = 1
                resultData = if (valid) now else "invalid"
            }
            return
        }
        if (intent.action != ACTION_SET_CLICK_PACKAGES) return
        if (intent.hasExtra(EXTRA_PACKAGES)) {
            val given = intent.getStringExtra(EXTRA_PACKAGES)
            val packages = ClickPolicy.parse(given)
            ClickPolicy.set(context, packages)
            val rejected = ClickPolicy.rejected(given)
            Log.i(LOG_TAG, "click packages set to $packages" +
                if (rejected.isNotEmpty()) " (ignored, not package names: $rejected)" else "")
        }
        if (isOrderedBroadcast) {
            resultCode = 1
            resultData = ClickPolicy.packages(context).joinToString(",")
        }
    }

    companion object {
        const val LOG_TAG = "PiPupControlConfig"
        const val ACTION_SET_CLICK_PACKAGES = "nl.rogro82.pipup.SET_CLICK_PACKAGES"
        const val EXTRA_PACKAGES = "packages"
        const val ACTION_SET_SCREEN_TOKEN = "nl.rogro82.pipup.SET_SCREEN_TOKEN"
        const val EXTRA_TOKEN = "token"
        const val ACTION_SET_WEB_MICROPHONE_ORIGINS = "nl.rogro82.pipup.SET_WEB_MICROPHONE_ORIGINS"
        const val EXTRA_ORIGINS = "origins"
        const val ACTION_SET_WATCH = "nl.rogro82.pipup.SET_WATCH"
        const val EXTRA_KEYS = "keys"
    }
}
