package nl.rogro82.pipup

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log

/// The start popup (1.4.0, #115): one popup saved with POST /launcher, shown when someone taps
/// PiPup's icon instead of the status screen. With nothing saved the icon does what it always did.
///
/// While one is saved, a second launcher entry ("PiPup settings", an activity-alias) is switched
/// on, so the status screen with its Fix buttons can still be reached with a remote.
object LauncherPopup {
    private const val LOG_TAG = "PiPupLauncher"
    private const val PREFS_NAME = "pipup_launcher"
    private const val KEY_POPUP = "popup"
    const val DEFAULT_ID = "launcher"
    const val SETTINGS_ALIAS = "nl.rogro82.pipup.SettingsLauncher"

    /// Same JSON as /notify. Without an id it gets one of its own, so a second tap on the icon
    /// finds the popup that is already up. Refuses a popup that would show nothing: saving `{}`
    /// would otherwise replace the status screen with an empty box.
    internal fun parse(json: ByteArray): PopupProps {
        val popup = Json.readValue(json, PopupProps::class.java)
            ?: throw IllegalArgumentException("failed to parse input")
        require(popup.media != null || !popup.title.isNullOrBlank() || !popup.message.isNullOrBlank()) {
            "a start popup needs a title, a message or media"
        }
        return if (popup.id.isNullOrBlank()) popup.copy(id = DEFAULT_ID) else popup
    }

    /// A tap on the icon carries a launcher category. Everything else that opens MainActivity
    /// (install.sh, ha-pipup over adb, the service notification, a Fix button, the install
    /// confirmation) names the component without one, and must keep opening the status screen;
    /// so must the "PiPup settings" entry.
    internal fun isIconTap(action: String?, categories: Set<String>?, component: String?): Boolean =
        action == Intent.ACTION_MAIN && component != SETTINGS_ALIAS && categories != null &&
            (Intent.CATEGORY_LEANBACK_LAUNCHER in categories || Intent.CATEGORY_LAUNCHER in categories)

    fun opensPopup(context: Context, intent: Intent?): Boolean =
        isIconTap(intent?.action, intent?.categories, intent?.component?.className) &&
            isSet(context) &&
            // without it the popup stays invisible; the status screen says so and has the button
            Permissions.granted(context, Permissions.KEY_OVERLAY) == true

    fun isSet(context: Context): Boolean = prefs(context).contains(KEY_POPUP)

    fun load(context: Context): PopupProps? = prefs(context).getString(KEY_POPUP, null)?.let { json ->
        runCatching { parse(json.toByteArray()) }
            .onFailure { Log.e(LOG_TAG, "saved start popup is unreadable: ${it.message}") }
            .getOrNull()
    }

    fun save(context: Context, json: ByteArray): PopupProps {
        val popup = parse(json)
        prefs(context).edit().putString(KEY_POPUP, String(json, Charsets.UTF_8)).commit()
        syncSettingsEntry(context)
        return popup
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_POPUP).commit()
        syncSettingsEntry(context)
    }

    /// Only touches the component when its state differs: each change makes the launcher reload.
    fun syncSettingsEntry(context: Context) {
        val alias = ComponentName(context.packageName, SETTINGS_ALIAS)
        val wanted = if (isSet(context)) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        runCatching {
            val pm = context.packageManager
            if (pm.getComponentEnabledSetting(alias) != wanted)
                pm.setComponentEnabledSetting(alias, wanted, PackageManager.DONT_KILL_APP)
        }.onFailure { Log.e(LOG_TAG, "cannot switch the settings entry: ${it.message}") }
    }

    private fun prefs(context: Context) =
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            context.applicationContext.createDeviceProtectedStorageContext()
        else context.applicationContext)
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
