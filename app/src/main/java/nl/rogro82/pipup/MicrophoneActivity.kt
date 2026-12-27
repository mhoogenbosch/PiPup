package nl.rogro82.pipup

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log

/// Invisible activity that only exists so PiPup counts as visible for a moment, while the
/// service adds the `microphone` foreground-service type (#114, see [MicForeground]).
///
/// Translucent, `noHistory`, no animation, and it finishes itself again, so nothing lands
/// in recents and whatever was in the foreground comes straight back.
class MicrophoneActivity : Activity() {

    override fun onResume() {
        super.onResume()
        Permissions.onActivityResumed()
        // Started while this activity is resumed: that is what Android checks.
        val intent = Intent(this, PiPupService::class.java).setAction(PiPupService.ACTION_MIC_FOREGROUND)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
            else startService(intent)
        } catch (ex: Throwable) {
            Log.e("PiPup", "Could not ask the service for the microphone type: ${ex.message}")
            MicForeground.flush()
        }
        Handler(Looper.getMainLooper()).postDelayed({ if (!isFinishing) finish() }, FINISH_DELAY_MS)
    }

    override fun onPause() {
        super.onPause()
        Permissions.onActivityPaused()
    }

    companion object {
        /// The service answers on the main thread right after onResume; this leaves margin.
        const val FINISH_DELAY_MS = 600L
    }
}
