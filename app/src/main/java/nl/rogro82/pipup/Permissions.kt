package nl.rogro82.pipup

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationManagerCompat

/// What PiPup was actually granted on this device.
///
/// An app cannot grant itself any of these: `appops` is shell/system territory, which is
/// exactly why the readme hands out adb commands. What it *can* do is report the truth, so
/// the status screen and /state show a missing overlay permission instead of leaving you
/// with an app that answers every request happily and never draws anything.
object Permissions {

    const val LOG_TAG = "Permissions"

    /// SYSTEM_ALERT_WINDOW - without it popups are accepted but never appear.
    fun overlay(context: Context): Boolean = try {
        Settings.canDrawOverlays(context)
    } catch (ex: Throwable) {
        Log.e(LOG_TAG, "Cannot query overlay permission: ${ex.message}")
        false
    }

    /// REQUEST_INSTALL_PACKAGES - needed for the self-update to install its download.
    fun installPackages(context: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls().also {
                mInstallCheckError = null
            }
        } else true
    } catch (ex: Throwable) {
        // Remember the failure: a swallowed exception here reports as MISSING and is
        // indistinguishable from a genuinely revoked permission - diagnose() shows it.
        mInstallCheckError = "${ex.javaClass.simpleName}: ${ex.message}"
        Log.e(LOG_TAG, "Cannot query install permission: ${ex.message}")
        false
    }

    @Volatile
    private var mInstallCheckError: String? = null

    /// Raw app-op mode ("allowed"/"ignored"/"errored"/"default"/...), or why it cannot
    /// be read. The interesting one is **default**: that is what every reinstall resets
    /// the op to, and canRequestPackageInstalls() answers false for it on the devices
    /// measured here - while a Settings screen may still show a friendly toggle. The
    /// raw mode tells those states apart where the boolean cannot.
    fun opMode(context: Context, op: String): String = try {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(op, android.os.Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(op, android.os.Process.myUid(), context.packageName)
        }
        when (mode) {
            AppOpsManager.MODE_ALLOWED -> "allowed"
            AppOpsManager.MODE_IGNORED -> "ignored"
            AppOpsManager.MODE_ERRORED -> "errored"
            AppOpsManager.MODE_DEFAULT -> "default"
            else -> "mode $mode"
        }
    } catch (ex: Throwable) {
        "unavailable: ${ex.message}"
    }

    /// TCL's vendor app-op that decides whether Android may restart a killed service.
    /// Returns null on devices that do not have the op at all (Fire TV, Nokia, Xiaomi, ...),
    /// which is a different thing from "not granted" and must not be reported as a problem.
    fun autoStart(context: Context): Boolean? = try {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(OP_AUTO_START, android.os.Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(OP_AUTO_START, android.os.Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: Throwable) {
        // IllegalArgumentException("Unknown operation string") on every non-TCL device
        null
    }

    /// Everything this device needs for popups to work. Vendor-specific and
    /// power-related grants are reported separately: they are optional.
    fun complete(context: Context): Boolean = overlay(context)

    /// Access to what plays (/media), or null where Android never gives it: on a low-RAM
    /// device the grant is ignored, so there is nothing to fix there.
    fun mediaSessions(context: Context): Boolean? = when {
        MediaSessions.hasAccess(context) -> true
        MediaSessions.lowRam(context) -> null
        else -> false
    }

    /// POST_NOTIFICATIONS (Android 13+): without it the ongoing "Service running"
    /// notification is hidden - and tapping it is the route [BLOCKED_ERROR] points to.
    /// null below Android 13, where the permission does not exist.
    fun notifications(context: Context): Boolean? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) try {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        } catch (_: Throwable) { false } else null

    fun granted(context: Context, key: String): Boolean? = when (key) {
        KEY_OVERLAY -> overlay(context)
        KEY_INSTALL -> installPackages(context)
        // An active admin is proof, and it outranks any feature flag: measured on a Fire
        // TV stick (AFTKRT, Android 11) that reports FEATURE_DEVICE_ADMIN as absent while
        // `dumpsys device_policy` lists this app's AdminReceiver as an enabled admin and
        // lockNow() works. Reporting null there contradicted /state's own sleepMethod.
        // null therefore means only: not active, and no sign the platform supports it.
        KEY_ADMIN -> when {
            PowerController.deviceAdminActive(context) -> true
            PowerController.deviceAdminSupported(context) -> false
            else -> null
        }
        KEY_ACCESSIBILITY -> PiPupAccessibilityService.enabledInSettings(context)
        KEY_AUTO_START -> autoStart(context)
        // 1.5.0 (#94): the two that were adb-only until now, and the Android 13 prompt
        KEY_USAGE -> ForegroundApp.granted(context)
        KEY_MEDIA -> mediaSessions(context)
        KEY_NOTIFICATIONS -> notifications(context)
        else -> null
    }

    fun asMap(context: Context): Map<String, Any?> = mapOf(
        "overlay" to overlay(context),
        "installPackages" to installPackages(context),
        "autoStart" to autoStart(context),
        "deviceAdmin" to granted(context, KEY_ADMIN),
        "accessibility" to PiPupAccessibilityService.enabledInSettings(context),
        // 0.33.0 (#88): usage access, for `foreground` in /state; optional
        "usage" to ForegroundApp.granted(context),
        // 1.1.0-beta.5 (#95): READ_TV_LISTINGS, for the Watch Next tile; adb only, optional
        "tvListings" to WatchNext.granted(context),
        // 1.5.0 (#94): access to what plays, and the Android 13+ notification permission
        "media" to mediaSessions(context),
        "notifications" to notifications(context),
        "complete" to complete(context),
        // which of these the app can hand to the user on screen (see fixIntent)
        "fixable" to FIXABLE_KEYS.associateWith { fixIntent(context, it) != null }
    )

    /// The adb command that grants this one, for the devices where the on-screen
    /// route does not exist. Shown on the TV and returned by /permissions/fix.
    fun adbCommand(key: String): String = when (key) {
        KEY_OVERLAY -> "adb shell appops set --user 0 $PACKAGE SYSTEM_ALERT_WINDOW allow"
        KEY_INSTALL -> "adb shell appops set --user 0 $PACKAGE REQUEST_INSTALL_PACKAGES allow"
        KEY_ADMIN -> "adb shell dpm set-active-admin $PACKAGE/.AdminReceiver"
        KEY_ACCESSIBILITY ->
            "adb shell settings put --user 0 secure enabled_accessibility_services " +
                    "<current value>:$PACKAGE/$PACKAGE.PiPupAccessibilityService"
        KEY_AUTO_START -> "adb shell cmd appops set --user 0 $PACKAGE android:auto_start allow"
        KEY_USAGE -> "adb shell appops set --user 0 $PACKAGE GET_USAGE_STATS allow"
        KEY_MEDIA -> "adb shell cmd notification allow_listener $PACKAGE/$PACKAGE.MediaListenerService"
        KEY_NOTIFICATIONS -> "adb shell pm grant $PACKAGE android.permission.POST_NOTIFICATIONS"
        else -> ""
    }

    /// The intent for a permission screen, without judging whether it leads anywhere.
    fun rawIntent(context: Context, key: String): Intent? = when (key) {
        KEY_OVERLAY -> Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        KEY_INSTALL -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else null
        // No feature-flag gate: the flag is false on devices where admins demonstrably do
        // register (see granted()), so the honest filter is the placeholder check in
        // fixIntent() - Fire OS answers this action with CTSDummyDeviceAdminActivity.
        KEY_ADMIN -> Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, AdminReceiver.component(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.permission_admin_explanation)
            )
        }
        KEY_ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        // 1.5.0 (#94): both are lists of apps, not per-package screens; the user finds PiPup in them
        KEY_USAGE -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        KEY_MEDIA -> Intent(ACTION_NOTIFICATION_LISTENER_SETTINGS)
        else -> null
    }

    /// Which activity would handle this intent, or null when nothing does *or* when the
    /// platform hides it from us. Those two are not the same thing, which is the whole
    /// reason [fixIntent] treats them differently.
    fun resolvedActivity(context: Context, intent: Intent): String? = try {
        @Suppress("DEPRECATION")
        context.packageManager.resolveActivity(intent, 0)?.activityInfo?.name
    } catch (ex: Throwable) {
        Log.e(LOG_TAG, "Cannot resolve ${intent.action}: ${ex.message}")
        null
    }

    /// A do-nothing activity that a vendor ships to satisfy Google's test suite.
    fun isPlaceholder(activity: String?): Boolean =
        activity != null && PLACEHOLDER_MARKERS.any { activity.contains(it, ignoreCase = true) }

    /// Intent that takes the user to the screen where this permission is granted, or null
    /// when this device has no such screen.
    ///
    /// Three outcomes, not two:
    ///
    /// * a real activity -> use it;
    /// * a **placeholder** (Fire OS answers `CTSDummyIntentHandler`, Google TV
    ///   `frameworkpackagestubs.Stubs`) -> refuse, because a button that visibly does
    ///   nothing is worse than no button, and show the adb command instead;
    /// * **nothing resolved** -> from Android 11 on still try (below it: no such screen). `resolveActivity()` is a query, and queries are
    ///   filtered by package visibility on Android 11+, while `startActivity()` is not - so
    ///   "I cannot see it" does not mean "it is not there". Refusing here would hide a
    ///   working button on any device whose forceQueryable list omits Settings.
    /// The underlying app-op name for a key, or null for keys that are not app-ops
    /// (device admin, accessibility - those are not appops-gated).
    private fun opFor(key: String): String? = when (key) {
        KEY_OVERLAY -> "android:system_alert_window"
        KEY_INSTALL -> "android:request_install_packages"
        // Not usage access: "ignored" is what the settings screen itself writes when someone
        // switches it off there, so it says nothing about the device blocking it.
        else -> null
    }

    /// True when the device has put this permission's app-op into an explicitly denied
    /// state (`errored` or `ignored`), as opposed to the neutral `default`. Measured on a
    /// TCL Smart TV Pro (Android 11): REQUEST_INSTALL_PACKAGES sat at `errored`, the
    /// settings screen opened but the toggle would not stick, and only adb could change
    /// it. So when this is true, sending the user to the screen is a dead end - the honest
    /// answer is the adb command.
    fun opBlocked(context: Context, key: String): Boolean {
        val op = opFor(key) ?: return false
        return opMode(context, op) in setOf("errored", "ignored")
    }

    fun fixIntent(context: Context, key: String): Intent? {
        // A device-blocked op cannot be granted from the settings screen (verified on
        // TCL: the screen opens, the toggle does not stick), so do not offer a button
        // that leads nowhere - callers fall back to showing the adb command.
        if (opBlocked(context, key)) return null
        if (key == KEY_MEDIA && MediaSessions.lowRam(context)) return null
        val intent = rawIntent(context, key) ?: return null
        val resolved = resolvedActivity(context, intent)
        // "Nothing resolved" is only ambiguous from Android 11 on, where package visibility
        // can hide a real screen. Below that it is the truth: measured on a Mi Box 4
        // (Android 9), whose TV settings have no overlay, listener or admin screen - the
        // button threw ActivityNotFoundException on every press and visibly did nothing.
        if (resolved == null && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return if (isPlaceholder(resolved)) null else intent
    }

    /// Put the screen that grants `key` in front of the user. Returns false when this
    /// device has no such screen (then only adb can do it) or the launch was refused.
    fun launchFix(context: Context, key: String): Boolean {
        val intent = fixIntent(context, key)
        if (intent == null) {
            record(key, false, null, "no screen for this permission on this device")
            return false
        }
        if (!canLaunchActivity(context)) {
            record(key, false, null, BLOCKED_ERROR)
            Log.w(LOG_TAG, "Not opening $key: $BLOCKED_ERROR")
            return false
        }
        val activity = resolvedActivity(context, intent)
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            record(key, true, activity, null)
            true
        } catch (ex: Throwable) {
            // ActivityNotFoundException = the screen really is absent; anything else is
            // usually the background-activity-launch restriction (see diagnose()).
            Log.e(LOG_TAG, "Cannot open the screen for $key: ${ex.message}")
            record(key, false, activity, "${ex.javaClass.simpleName}: ${ex.message}")
            false
        }
    }

    /// Bring PiPup's own status screen forward, which lists every permission with its
    /// own fix button - the useful landing spot when nothing specific was asked for.
    fun launchApp(context: Context): Boolean {
        if (!canLaunchActivity(context)) {
            record("app", false, "MainActivity", BLOCKED_ERROR)
            Log.w(LOG_TAG, "Not opening the app: $BLOCKED_ERROR")
            return false
        }
        return launchAppUnchecked(context)
    }

    private fun launchAppUnchecked(context: Context): Boolean = try {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        record("app", true, "MainActivity", null)
        true
    } catch (ex: Throwable) {
        Log.e(LOG_TAG, "Cannot open the app: ${ex.message}")
        record("app", false, "MainActivity", "${ex.javaClass.simpleName}: ${ex.message}")
        false
    }

    /// First permission that is missing and has an on-screen route, if any.
    fun firstMissing(context: Context): String? =
        neededKeys(PowerController.sleepMethod(context) != null).firstOrNull {
            granted(context, it) == false && fixIntent(context, it) != null
        }

    /// The permissions `what=next` walks through. Device admin and accessibility are two
    /// routes to the same thing (screen off): with one of them working, the other is not
    /// missing (1.4.1).
    internal fun neededKeys(canSleep: Boolean): List<String> =
        if (canSleep) CORE_KEYS - setOf(KEY_ADMIN, KEY_ACCESSIBILITY) else CORE_KEYS

    /// Everything a remote helper needs to see why a fix button did or did not appear,
    /// without asking the reporter for adb and a logcat.
    fun diagnose(context: Context): Map<String, Any?> = mapOf(
        "sdk" to Build.VERSION.SDK_INT,
        "device" to mapOf(
            "model" to Build.MODEL,
            "manufacturer" to Build.MANUFACTURER,
            "android" to Build.VERSION.RELEASE
        ),
        "permissions" to asMap(context),
        // Raw app-op modes: the boolean above collapses "default" (what a reinstall
        // resets to) and "ignored" into the same false - these do not.
        "opModes" to mapOf(
            "installPackages" to opMode(context, "android:request_install_packages"),
            "overlay" to opMode(context, "android:system_alert_window"),
            "usage" to opMode(context, "android:get_usage_stats")
        ),
        "installCheckError" to mInstallCheckError,
        // App-ops are per user: a Settings screen looked at under another profile
        // (e.g. a kids profile on Google TV) shows that profile's state, not ours.
        "user" to android.os.Process.myUserHandle().toString(),
        "targetSdk" to context.applicationInfo.targetSdkVersion,
        // Starting an activity from the background is restricted from Android 10 on, and
        // holding SYSTEM_ALERT_WINDOW is one of the exemptions - so the one case where the
        // overlay permission is missing is also the case where opening its settings screen
        // can be blocked. Worth reporting, because the failure is silent.
        "backgroundLaunchExempt" to canLaunchActivity(context),
        "activityVisible" to activityVisible,
        "deviceAdminSupported" to PowerController.deviceAdminSupported(context),
        "screens" to FIXABLE_KEYS.associateWith { key ->
            val intent = rawIntent(context, key)
            val resolved = intent?.let { resolvedActivity(context, it) }
            mapOf(
                "granted" to granted(context, key),
                "action" to intent?.action,
                "resolvedActivity" to resolved,
                "placeholder" to isPlaceholder(resolved),
                "fixable" to (fixIntent(context, key) != null),
                "adb" to adbCommand(key)
            )
        },
        "lastFix" to lastFix()
    )

    /// Outcome of the most recent fix attempt, so a report can show what actually happened
    /// instead of "it does not work".
    private fun lastFix(): Map<String, Any?>? {
        val fix = mLastFix ?: return null
        return fix + mapOf(
            "secondsAgo" to (android.os.SystemClock.elapsedRealtime() - (fix["at"] as Long)) / 1000
        ) - "at"
    }

    private fun record(what: String, ok: Boolean, activity: String?, error: String?) {
        mLastFix = mapOf(
            "what" to what,
            "ok" to ok,
            "activity" to activity,
            "error" to error,
            "at" to android.os.SystemClock.elapsedRealtime()
        )
    }

    /// written from HTTP worker threads, read by /permissions/diagnose
    @Volatile
    private var mLastFix: Map<String, Any?>? = null

    /// How many of this app's activities are resumed right now.
    ///
    /// A counter, not a flag: the exemption the platform applies is "this *app* has a
    /// visible window", and PiPup has more than one activity. A boolean set by
    /// MainActivity alone read false the moment WakeActivity came up in front of it -
    /// which is exactly what /permissions/fix does one step before launching - so a fix
    /// requested on a sleeping TV refused itself.
    private val mVisibleActivities = java.util.concurrent.atomic.AtomicInteger(0)

    val activityVisible: Boolean
        get() = mVisibleActivities.get() > 0

    fun onActivityResumed() {
        mVisibleActivities.incrementAndGet()
    }

    fun onActivityPaused() {
        mVisibleActivities.updateAndGet { if (it > 0) it - 1 else 0 }
    }

    /// Whether this app may start an activity right now.
    ///
    /// From Android 10 on, starting an activity from the background is blocked unless the
    /// app is exempt, and a foreground service is explicitly *not* an exemption. Holding
    /// SYSTEM_ALERT_WINDOW is one - which produces a nasty circle: the case where the
    /// overlay permission is missing is exactly the case where its own settings screen
    /// cannot be opened. Worse, a blocked launch does not throw; it is silently dropped.
    /// So this is checked up front instead of pretending the request succeeded.
    ///
    /// 1.4.1: an app whose accessibility service is connected is exempt as well, and before
    /// Android 10 there is no such rule.
    fun canLaunchActivity(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || activityVisible || overlay(context) ||
            PiPupAccessibilityService.connected() || PiPupControlService.connected()

    const val KEY_OVERLAY = "overlay"
    const val KEY_INSTALL = "install"
    const val KEY_ADMIN = "admin"
    const val KEY_ACCESSIBILITY = "accessibility"
    const val KEY_AUTO_START = "autoStart"
    /// 1.5.0 (#94): usage access (the app in front), listener access (what plays) and the
    /// Android 13+ notification permission
    const val KEY_USAGE = "usage"
    const val KEY_MEDIA = "media"
    const val KEY_NOTIFICATIONS = "notifications"

    /// Order matters: this is what "fix the first thing that is missing" walks through.
    val CORE_KEYS = listOf(KEY_OVERLAY, KEY_INSTALL, KEY_ADMIN, KEY_ACCESSIBILITY)

    /// Everything with a settings screen somewhere (POST /permissions/fix?what=). The
    /// notification permission is not here: it is a runtime prompt, which only a visible
    /// activity can show (MainActivity does), never a request from the LAN.
    val FIXABLE_KEYS = CORE_KEYS + listOf(KEY_USAGE, KEY_MEDIA)

    /// The constant exists since API 22 but is hidden from the SDK on some levels.
    private const val ACTION_NOTIFICATION_LISTENER_SETTINGS = "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"

    /// Said in one line, because it travels to Home Assistant and into bug reports.
    const val BLOCKED_ERROR =
        "Android blocks starting an activity from the background unless the overlay " +
                "permission is granted; open PiPup on the TV (or tap its notification) " +
                "and use the button on its status screen"

    private const val PACKAGE = "nl.rogro82.pipup"
    private const val OP_AUTO_START = "android:auto_start"

    /// Class-name fragments of the do-nothing activities vendors ship to satisfy CTS.
    private val PLACEHOLDER_MARKERS = listOf("CTSDummy", "frameworkpackagestubs")
}
