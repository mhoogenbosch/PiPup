package nl.rogro82.pipup

import android.content.Context
import android.net.Uri
import android.os.Build

/// WebView microphone access is opt-in and limited to HTTPS origins explicitly configured
/// through ControlConfigReceiver (which is guarded by WRITE_SECURE_SETTINGS).
object WebMicrophonePolicy {
    private const val PREFS_NAME = "pipup_control"
    private const val KEY_ORIGINS = "webMicrophoneOrigins"

    /// Accept root HTTPS origins only, and store their canonical origin form.
    internal fun normalizeOrigin(value: String?): String? {
        val raw = value?.trim().orEmpty()
        if (raw.isEmpty() || raw.any { it.isWhitespace() }) return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        if (!uri.isHierarchical || !uri.isAbsolute || uri.scheme?.lowercase() != "https") return null
        val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        if (uri.userInfo != null || (!uri.path.isNullOrEmpty() && uri.path != "/") ||
            uri.query != null || uri.fragment != null) return null
        val port = uri.port
        if (port !in -1..65535 || port == 0) return null
        return "https://$host" + if (port == -1 || port == 443) "" else ":$port"
    }

    internal fun parse(value: String?): List<String> = value.orEmpty()
        .split(',', ';', '\n', '\t', ' ')
        .mapNotNull(::normalizeOrigin)
        .distinct()

    fun origins(context: Context): List<String> = parse(prefs(context).getString(KEY_ORIGINS, null))

    fun allows(context: Context, origin: Uri): Boolean {
        val normalized = normalizeOrigin(origin.toString()) ?: return false
        return normalized in origins(context)
    }

    fun set(context: Context, value: String?): List<String> {
        val configured = parse(value)
        prefs(context).edit().putString(KEY_ORIGINS, configured.joinToString(",")).commit()
        return configured
    }

    private fun prefs(context: Context) =
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            context.applicationContext.createDeviceProtectedStorageContext()
        else context.applicationContext)
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
