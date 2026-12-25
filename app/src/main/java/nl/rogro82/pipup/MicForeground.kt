package nl.rogro82.pipup

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log

/// The microphone for a web popup on Android 11+ (#114).
///
/// Android 11 only lets an app record while one of its activities is visible, or from a
/// foreground service of type `microphone` that was started while one of its activities
/// was visible (the "while-in-use" rule). PiPup's service starts at boot, in the
/// background, and its popups are overlay windows, which do not count as visible: Android
/// refuses the recording outright ("getInputForAttr permission denied: recording not
/// allowed") even with RECORD_AUDIO granted. Android 10 has no such rule, which is why the
/// microphone worked on the panel it was tested on.
///
/// So before the first microphone grant, a translucent [MicrophoneActivity] is shown for a
/// moment and, while it is visible, the service enters the foreground again with the
/// `microphone` type added. That type then holds for as long as the service runs; only a
/// restart of the service (reboot, kill) needs the step again.
object MicForeground {
    private const val LOG_TAG = "PiPup"

    /// Long enough for the activity to come up and the service to answer.
    private const val TIMEOUT_MS = 4000L

    /// The service holds the `microphone` type right now.
    @Volatile var active = false

    /// The next startForeground() should ask for the `microphone` type.
    @Volatile var wanted = false

    // lazy: the unit tests use this object without a main looper
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val pending = mutableListOf<() -> Unit>()
    private var launching = false

    /// Android 11 (API 30) brought the while-in-use rule for the microphone.
    fun needed(sdk: Int = Build.VERSION.SDK_INT) = sdk >= Build.VERSION_CODES.R

    /// The foreground-service type to pass to startForeground(): `specialUse` on
    /// Android 14+ as before, plus `microphone` on Android 11+ when asked for.
    fun serviceType(sdk: Int, microphone: Boolean): Int {
        val base = if (sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        return if (microphone && needed(sdk)) base or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        else base
    }

    /// Main thread. Runs [then] once the service holds the `microphone` type, at once when
    /// it already does or the device is older than Android 11, or after a timeout: the
    /// grant then goes ahead and the page gets the same error as before this step existed.
    fun ensure(context: Context, then: () -> Unit) {
        if (!needed() || active) { then(); return }
        pending += then
        if (launching) return
        launching = true
        try {
            context.startActivity(
                Intent(context, MicrophoneActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            )
        } catch (ex: Throwable) {
            Log.e(LOG_TAG, "Could not show the microphone activity: ${ex.message}")
        }
        handler.postDelayed({ flush() }, TIMEOUT_MS)
    }

    /// Main thread. Runs every waiting grant.
    fun flush() {
        handler.removeCallbacksAndMessages(null)
        launching = false
        val waiting = pending.toList()
        pending.clear()
        waiting.forEach { runCatching(it) }
    }
}
