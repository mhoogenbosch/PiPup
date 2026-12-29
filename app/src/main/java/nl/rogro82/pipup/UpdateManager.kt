package nl.rogro82.pipup

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicLong

/// Self-update from the fork's GitHub releases.
///
/// Sideloaded TVs have no store to update them, and adb is not something every
/// user has set up — so the app checks for a newer release itself and can install
/// it on request (from its own popup or from the Home Assistant integration).
///
/// Android only allows an APK to replace an installed one when both are signed
/// with the same key, so a tampered download cannot be installed over this app. That says
/// nothing about an APK with another package name, so since 1.4.1 the installer is told to
/// accept only PiPup's own package (see [installLatest]).
/// On Android 12+ a self-update runs silently (USER_ACTION_NOT_REQUIRED); older
/// versions always show the system's install confirmation on the TV.
object UpdateManager {
    private const val LOG_TAG = "PiPupUpdate"
    /// Where releases come from (0.24.0), set by the service from prefs:
    /// `github:<owner>/<repo>` reads that repo's latest release; an `http(s)://`
    /// folder URL reads `<folder>/releases.json` (GitHub's releases API answer saved
    /// as is, e.g. a LAN mirror kept by Home Assistant) and takes the first release
    /// that is neither draft nor prerelease. Its APK is `<folder>/<asset name>`, so a
    /// TV with no internet can still update.
    const val DEFAULT_SOURCE = "github:mhoogenbosch/PiPup"
    private const val HA_PIPUP_RELEASES_URL =
        "https://api.github.com/repos/mhoogenbosch/ha-pipup/releases/latest"
    @Volatile var source: String = DEFAULT_SOURCE

    private val GITHUB_SOURCE = Regex("^github:([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)$")

    fun isValidSource(value: String): Boolean =
        GITHUB_SOURCE.matches(value) || value.startsWith("http://") || value.startsWith("https://")

    /// Oldest ha-pipup release that can drive EVERY field this app accepts (0.25.0 adds
    /// the `whep` media type, sent as `whep_url` from ha-pipup 1.23.0). Bump ONLY when a new app
    /// release adds request fields the integration must know about — part of the release
    /// checklist, not something that tracks GitHub.
    const val MIN_HA_PIPUP = "1.28.0"
    private const val INSTALL_ACTION = "nl.rogro82.pipup.INSTALL_RESULT"
    private const val NET_TIMEOUT_MS = 15000
    private const val MAX_REDIRECTS = 5
    /// An attempt that has not concluded within this window is considered abandoned
    /// (typically: the on-TV confirmation was never accepted) and may be replaced.
    private const val INSTALL_TIMEOUT_MS = 15 * 60 * 1000L

    /// Result of the most recent check; read by /state on the web-server thread.
    @Volatile var latestVersion: String? = null
        private set
    /// Latest ha-pipup release tag — BY DEFINITION the recommended integration version,
    /// so there is nothing to keep in sync by hand. null until the first successful check.
    @Volatile var haPipupLatest: String? = null
        private set
    @Volatile var downloadUrl: String? = null
        private set
    @Volatile var lastCheckedAt: Long = 0L
        private set
    @Volatile var lastError: String? = null
        private set
    /// Where a running self-update is (0.23.0): "downloading" while the APK streams in,
    /// "installing" once it is handed to the PackageInstaller. null when idle; /state reports
    /// "awaiting_confirmation" instead while Android < 12 waits for the remote press.
    @Volatile private var installPhase: String? = null
    /// Bytes of the APK received so far, and its size from Content-Length (-1 = unknown).
    @Volatile var downloadedBytes: Long = 0L
        private set
    @Volatile var downloadTotalBytes: Long = -1L
        private set

    /// Which trust store the updater's connections use: "composite" (system + bundled
    /// ISRG Root X1), "platform-default: <why>" when building the composite failed, or
    /// "unbuilt" until the first connection forces the lazy build. Reported in /state
    /// so a TLS problem on a remote device can be diagnosed without adb (#41).
    @Volatile var tlsFactoryKind: String = "unbuilt"
        private set

    /// 0 = idle; otherwise the elapsedRealtime the current attempt started at. A
    /// timestamp instead of a boolean, because an attempt can die without its result
    /// receiver ever firing: pre-Android-12 the system confirmation has to be accepted
    /// ON the TV, and a dialog nobody accepts (screen off, remote out of reach) used to
    /// leave the flag stuck true forever - every later install answered "an update is
    /// already running" until the service restarted. Seen in the field.
    private val installStartedAt = AtomicLong(0)

    /// The system's install-confirmation intent (Android < 12, or whenever the platform
    /// insists on one). Kept so it can be re-shown: launched blind from the background
    /// it flashes on screen and disappears (seen on a TCL, Android 11), leaving the
    /// session waiting forever on a dialog nobody can reach. The service turns this
    /// into a popup with a button - a press gives the app a visible window, and an
    /// activity started from one keeps focus.
    @Volatile var pendingConfirm: Intent? = null
        private set

    /// Set by the service; called (on a background thread) when the installer asks for
    /// on-screen confirmation. Since 0.26.1 the service answers by taking its popups down
    /// and launching the dialog from a foreground Activity (see [confirmLaunchState]).
    @Volatile var onPendingUserAction: (() -> Unit)? = null

    /// Set by the service; called (on a background thread) with the error text when the
    /// installer reports a failure, so the TV can show it instead of going quiet (#41).
    @Volatile var onInstallFailed: ((String) -> Unit)? = null

    // ── Confirmation-launch diagnostics (0.26.1, #41) ───────────────────────────────
    // On a Xiaomi projector (Android 6, MIUI installer) the confirmation was cancelled by
    // the system before it drew anything: `INSTALL_CANCELED_BY_USER`. Whether that is the
    // platform refusing (result within milliseconds) or someone pressing cancel (seconds)
    // is invisible from the status alone, so /state.update.confirmLaunch records what
    // triggered the launch, which path it took, the Activity result and the time to the
    // installer's verdict.
    @Volatile var confirmTrigger: String? = null
    @Volatile var confirmLaunchPath: String? = null
        private set
    @Volatile private var confirmLaunchedAt: Long = 0L
    @Volatile var confirmActivityResult: String? = null
        private set
    @Volatile var confirmResult: String? = null
        private set
    @Volatile var confirmResultMs: Long? = null
        private set

    fun noteConfirmLaunched(path: String) {
        confirmLaunchPath = path
        confirmLaunchedAt = android.os.SystemClock.elapsedRealtime()
        confirmActivityResult = null
        confirmResult = "pending"
        confirmResultMs = null
    }

    fun noteConfirmLaunchFailed(path: String, why: String?) {
        confirmLaunchPath = path
        confirmLaunchedAt = 0L
        confirmResult = "launch failed: ${why ?: "unknown"}"
        confirmResultMs = null
    }

    /// Result of the confirmation Activity itself (RESULT_OK = -1, RESULT_CANCELED = 0);
    /// the installer's own verdict follows separately through the status receiver.
    fun noteConfirmActivityResult(resultCode: Int) {
        val ms = confirmLaunchedAt.takeIf { it != 0L }
            ?.let { android.os.SystemClock.elapsedRealtime() - it }
        confirmActivityResult = (if (resultCode == -1) "OK" else "CANCELED($resultCode)") +
            (ms?.let { " after $it ms" } ?: "")
    }

    private fun noteConfirmOutcome(outcome: String) {
        if (confirmLaunchedAt != 0L) {
            confirmResultMs = android.os.SystemClock.elapsedRealtime() - confirmLaunchedAt
        }
        confirmResult = outcome
    }

    private fun resetConfirmDiagnostics() {
        confirmLaunchPath = null
        confirmLaunchedAt = 0L
        confirmActivityResult = null
        confirmResult = null
        confirmResultMs = null
    }

    /// `null` until a confirmation has been launched in this process.
    fun confirmLaunchState(): Map<String, Any?>? = confirmLaunchPath?.let {
        mapOf(
            "trigger" to confirmTrigger,
            "path" to it,
            "activityResult" to confirmActivityResult,
            "result" to confirmResult,
            "resultMs" to confirmResultMs
        )
    }

    fun clearPendingConfirm() {
        pendingConfirm = null
    }

    /// True while an install is waiting for the on-screen confirmation the platform
    /// demands on Android < 12 — distinct from actively installing, so a controller
    /// can say "confirm on the TV" instead of a bare "installing" or "already running".
    val pendingUserAction: Boolean
        get() = pendingConfirm != null

    /// Whether a self-update can run without an on-screen confirmation (Android 12+).
    val silentInstall: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    /// Give up a stalled attempt (its confirmation popup expired unconfirmed), so
    /// /state stops reporting an install in progress and the update can be retried.
    fun abandonPending() {
        val id = pendingSessionId
        val installer = pendingInstaller
        if (id != -1 && installer != null) {
            runCatching { installer.abandonSession(id) }
                .onFailure { Log.w(LOG_TAG, "abandonSession($id) failed: ${it.message}") }
        }
        clearPendingSession()
        pendingConfirm = null
        installStartedAt.set(0)
        resetProgress()
    }

    val isInstalling: Boolean
        get() = installStartedAt.get().let {
            it != 0L && android.os.SystemClock.elapsedRealtime() - it < INSTALL_TIMEOUT_MS
        }

    /// Phase reported in /state: null when no install is running.
    val phase: String?
        get() = when {
            !isInstalling -> null
            pendingConfirm != null -> "awaiting_confirmation"
            else -> installPhase
        }

    /// Download progress 0-100 while downloading; null in every other phase, and when the
    /// server sent no Content-Length (a percentage would then be a guess).
    val downloadProgress: Int?
        get() {
            if (phase != "downloading") return null
            val total = downloadTotalBytes
            if (total <= 0) return null
            return (downloadedBytes * 100 / total).toInt().coerceIn(0, 100)
        }

    private fun resetProgress() {
        installPhase = null
        downloadedBytes = 0L
        downloadTotalBytes = -1L
    }

    /// True when GitHub advertises a release newer than the running build.
    val updateAvailable: Boolean
        get() = latestVersion?.let { isNewer(it, BuildConfig.VERSION_NAME) } ?: false

    /// Refresh the recommended integration version (= the latest ha-pipup release).
    /// Non-fatal by design: any miss (offline, rate limit) keeps the previous value.
    private fun refreshHaPipupLatest() {
        try {
            val conn = (URL(HA_PIPUP_RELEASES_URL).openConnection() as HttpURLConnection).apply {
                applyUpdaterTls(this)
                connectTimeout = NET_TIMEOUT_MS
                readTimeout = NET_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "PiPup/${BuildConfig.VERSION_NAME}")
            }
            if (conn.responseCode != 200) return
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            Json.readTree(body).path("tag_name").asText("").removePrefix("v")
                .takeIf { it.isNotBlank() }?.let { haPipupLatest = it }
        } catch (_: Throwable) { /* keep the cached value */ }
    }

    /// Query the GitHub releases API. Blocking — call from a background thread.
    fun check(): Boolean {
        val src = source
        val github = GITHUB_SOURCE.matchEntire(src)
        // the recommended-integration lookup needs GitHub; a LAN-folder TV has none
        if (github != null) refreshHaPipupLatest()
        val folder = if (github == null) src.trimEnd('/') else null
        val releasesUrl = if (github != null)
            "https://api.github.com/repos/${github.groupValues[1]}/${github.groupValues[2]}/releases/latest"
        else "$folder/releases.json"
        return try {
            val conn = (URL(releasesUrl).openConnection() as HttpURLConnection).apply {
                applyUpdaterTls(this)
                connectTimeout = NET_TIMEOUT_MS
                readTimeout = NET_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "PiPup/${BuildConfig.VERSION_NAME}")
            }
            if (conn.responseCode != 200) {
                // 403 from GitHub is almost always the anonymous rate limit (60/h per IP).
                lastError = "${if (github != null) "GitHub" else releasesUrl} returned ${conn.responseCode}"
                Log.w(LOG_TAG, "Update check failed: ${lastError}")
                return false
            }
            val body = conn.inputStream.use { String(readCapped(it, MAX_RELEASES_BYTES), Charsets.UTF_8) }
            val parsed = Json.readTree(body)
            // a folder holds the releases LIST; pick like the Kiosk Satellite mirror does
            val node = if (parsed.isArray) parsed.firstOrNull {
                !it.path("draft").asBoolean(false) && !it.path("prerelease").asBoolean(false)
            } ?: run {
                lastError = "no release in $releasesUrl"
                return false
            } else parsed
            val version = node.path("tag_name").asText("").removePrefix("v").ifBlank { null }
            val asset = node.path("assets").firstOrNull {
                it.path("name").asText("").endsWith(".apk")
            }
            // 1.4.1: a release is published a few minutes before its APK is attached. Taking
            // the version then announced an update that could not be installed, and used up
            // its one announcement. Keep what was known; the next check finds the APK.
            if (asset == null) {
                lastError = "release $version has no APK yet"
                return false
            }
            latestVersion = version
            downloadUrl = if (folder != null) "$folder/${asset.path("name").asText()}"
                else asset.path("browser_download_url").asText("").ifBlank { null }
            lastCheckedAt = System.currentTimeMillis()
            lastError = null
            Log.d(LOG_TAG, "Latest release: $latestVersion (running ${BuildConfig.VERSION_NAME})")
            true
        } catch (ex: Throwable) {
            lastError = ex.message ?: ex.javaClass.simpleName
            Log.w(LOG_TAG, "Update check failed: ${lastError}")
            false
        }
    }

    /// Download the release APK and hand it to the package installer. Blocking —
    /// call from a background thread.
    ///
    /// NB despite the name this installs the LAST CHECKED release, not whatever is
    /// newest on GitHub right now: it uses the `downloadUrl` that [check] cached.
    /// Callers that act on a user request must call [check] first, or they can hand
    /// the installer a stale APK.
    ///
    /// Returns an error message, or null on success
    /// (success here means "handed to the installer": the actual result arrives
    /// asynchronously in the install receiver).
    /// TLS for the updater's own connections: the system trust store PLUS ISRG Root X1.
    ///
    /// GitHub's *release assets* live on `*.githubusercontent.com`, whose chain anchors on
    /// ISRG Root X1 (Let's Encrypt) — a root Android only ships from 7.1.1. On Android 6
    /// the update check succeeds (api.github.com anchors on USERTrust, which 6 has) but the
    /// download dies with "Trust anchor for certification path not found" (#41, Xiaomi
    /// projector). Bundling that one public root and accepting system-or-ISRG restores the
    /// self-update there with full chain validation — no trust-all anywhere. Integrity is
    /// double-locked anyway: the platform refuses an update APK whose signing certificate
    /// differs or whose versionCode is lower. Falls back to the default factory when
    /// anything in the setup throws, so modern devices can never be worse off.
    private val legacySafeSocketFactory: SSLSocketFactory? by lazy {
        try {
            // Feed DER bytes, never the PEM text: Android 6's Conscrypt only treats the stream
            // as PEM when its very FIRST byte is '-', so the raw string's leading newline sent
            // it down the DER path ("asn1_check_tlen:WRONG_TAG") and the bundled root was
            // never loaded (#41, seen via update.tlsFactory). DER parses on every version.
            val der = pemToDer(ISRG_ROOT_X1_PEM) { android.util.Base64.decode(it, android.util.Base64.DEFAULT) }
            val cf = CertificateFactory.getInstance("X.509")
            val isrg = cf.generateCertificate(der.inputStream()) as X509Certificate

            fun managerFor(keyStore: KeyStore?): X509TrustManager {
                val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
                tmf.init(keyStore)
                return tmf.trustManagers.filterIsInstance<X509TrustManager>().first()
            }

            val system = managerFor(null) // null = the platform's default trust store
            val extra = managerFor(KeyStore.getInstance(KeyStore.getDefaultType()).apply {
                load(null, null)
                setCertificateEntry("isrg-root-x1", isrg)
            })

            val composite = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
                    system.checkClientTrusted(chain, authType)

                override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
                    try {
                        system.checkServerTrusted(chain, authType)
                    } catch (ex: java.security.cert.CertificateException) {
                        extra.checkServerTrusted(chain, authType) // full validation against ISRG Root X1
                    }
                }

                override fun getAcceptedIssuers(): Array<X509Certificate> =
                    system.acceptedIssuers + extra.acceptedIssuers
            }

            SSLContext.getInstance("TLS").apply {
                init(null, arrayOf(composite), null)
            }.socketFactory.also { tlsFactoryKind = "composite" }
        } catch (ex: Throwable) {
            Log.w(LOG_TAG, "legacy TLS factory unavailable, using platform default: ${ex.message}")
            tlsFactoryKind = "platform-default: ${ex.message ?: ex.javaClass.simpleName}"
            null
        }
    }

    /// Open `startUrl` and follow redirects MANUALLY (max MAX_REDIRECTS hops), applying
    /// the updater trust store to every hop. HttpURLConnection's automatic redirect
    /// handling creates a fresh connection for the target that does NOT inherit this
    /// connection's sslSocketFactory — so the GitHub asset download
    /// (github.com → release-assets.githubusercontent.com, whose chain anchors on
    /// ISRG Root X1) was validated against the system store only, and Android 6
    /// failed it with "Trust anchor not found" even with the root bundled (#41).
    private fun openWithRedirects(startUrl: String, readTimeoutMs: Int): HttpURLConnection {
        var url = URL(startUrl)
        for (hop in 0 until MAX_REDIRECTS) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                applyUpdaterTls(this)
                connectTimeout = NET_TIMEOUT_MS
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "PiPup/${BuildConfig.VERSION_NAME}")
            }
            if (conn.responseCode in 300..399) {
                val location = conn.getHeaderField("Location")
                    ?: return conn // malformed redirect: let the caller report the code
                conn.disconnect()
                url = URL(url, location) // URL(base, spec) also resolves relative Locations
            } else {
                return conn
            }
        }
        throw Exception("too many redirects (> $MAX_REDIRECTS) for $startUrl")
    }

    /// Apply the updater trust store to a connection (no-op for plain http and on failure).
    private fun applyUpdaterTls(conn: HttpURLConnection) {
        val factory = legacySafeSocketFactory ?: return
        (conn as? HttpsURLConnection)?.sslSocketFactory = factory
    }

    /// Returns null once the session is committed, else the reason it was not. Every
    /// non-null result is also stored in [lastError] (2026-10-08), so a refusal is visible
    /// in /state even when the caller (POST /update, the popup button) drops the value.
    fun installLatest(context: Context): String? {
        val url = downloadUrl ?: return "no download URL (run a check first)".also { lastError = it }
        val now = android.os.SystemClock.elapsedRealtime()
        val running = installStartedAt.get()
        if (running != 0L && now - running < INSTALL_TIMEOUT_MS) {
            return "an update is already running".also { lastError = it }
        }
        // idle, or a stale attempt past its deadline: claim (or steal) the slot
        if (!installStartedAt.compareAndSet(running, now)) {
            return "an update is already running".also { lastError = it }
        }

        resetProgress()
        installPhase = "downloading"
        // Hoisted out of the try (2026-10-08): a session that is created but never
        // committed must be abandoned, or its staged APK stays on disk until reboot.
        var installer: PackageInstaller? = null
        var sessionId = -1
        var staged: File? = null   // Android 6 only, see below
        return try {
            val conn = openWithRedirects(url, readTimeoutMs = 60000)
            if (conn.responseCode != 200) {
                return "download failed: HTTP ${conn.responseCode}".also {
                    Log.w(LOG_TAG, it)
                    lastError = it   // 0.19.1: synchronous failures were invisible in /state
                    installStartedAt.set(0)
                    resetProgress()
                }
            }
            // Header instead of contentLengthLong: that one needs API 24, minSdk is 23.
            downloadTotalBytes = conn.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            if (downloadTotalBytes > MAX_APK_BYTES) throw Exception("APK too large ($downloadTotalBytes bytes)")

            installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            )
            // 1.4.1: only PiPup itself. From Android 7 on the installer refuses an APK with
            // another package name; Android 6 does not look at this, so there it is checked
            // on a copy on disk before the session gets it.
            params.setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) staged = File(context.cacheDir, "update.apk")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Self-update without a confirmation dialog. Only honoured on
                // Android 12+; older devices show the system installer UI, which
                // someone has to accept with the remote.
                params.setRequireUserAction(
                    PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                )
            }

            staged?.let { file ->
                conn.inputStream.use { input -> file.outputStream().use { copyApk(input, it, count = true) } }
                requireWholeDownload()
                @Suppress("DEPRECATION")
                val found = context.packageManager.getPackageArchiveInfo(file.path, 0)?.packageName
                if (found != context.packageName) throw Exception("not a PiPup APK (${found ?: "unreadable"})")
            }

            sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                session.openWrite("pipup.apk", 0, -1).use { out ->
                    val file = staged
                    if (file != null) file.inputStream().use { copyApk(it, out, count = false) }
                    else conn.inputStream.use { copyApk(it, out, count = true) }
                    session.fsync(out)
                }
                requireWholeDownload()
                installPhase = "installing"
                registerResultReceiver(context)
                session.commit(pendingIntent(context, sessionId).intentSender)
            }
            // committed: the installer owns it now; kept so abandonPending() can drop a
            // session that waits for an on-screen confirmation nobody gives
            pendingSessionId = sessionId
            pendingInstaller = installer
            Log.i(LOG_TAG, "Update session $sessionId committed for v$latestVersion")
            lastError = null
            null
        } catch (ex: Throwable) {
            if (installer != null && sessionId != -1) {
                runCatching { installer.abandonSession(sessionId) }
                    .onFailure { Log.w(LOG_TAG, "abandonSession($sessionId) failed: ${it.message}") }
            }
            installStartedAt.set(0)
            resetProgress()
            val msg = if (ex is TruncatedDownload) ex.message!!
                else "install failed: ${ex.message ?: ex.javaClass.simpleName}"
            msg.also {
                Log.e(LOG_TAG, it, ex)
                lastError = it   // 0.19.1: a download/commit exception now shows in /state
            }
        } finally {
            staged?.let { runCatching { it.delete() } }
        }
    }

    /// Copy by hand instead of copyTo() so /state can report progress (0.23.0), and so a
    /// server that never stops sending cannot fill the TV's storage (1.4.1).
    private fun copyApk(input: InputStream, out: OutputStream, count: Boolean) {
        val buffer = ByteArray(64 * 1024)
        var copied = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            copied += n
            if (copied > MAX_APK_BYTES) throw Exception("APK too large (over $MAX_APK_BYTES bytes)")
            out.write(buffer, 0, n)
            if (count) downloadedBytes += n
        }
    }

    /// A connection that drops mid-body ends the stream like a normal EOF, so a truncated APK
    /// would otherwise be committed and fail as "invalid package" (or worse, be parsed). Only
    /// checkable when the server sent a length.
    private fun requireWholeDownload() {
        val total = downloadTotalBytes
        if (total > 0 && downloadedBytes != total) {
            throw TruncatedDownload("download failed: truncated ($downloadedBytes of $total bytes)")
        }
    }

    /// The whole of [input], or an exception once it is longer than [max] bytes.
    internal fun readCapped(input: InputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > max) throw Exception("answer too large (over $max bytes)")
            out.write(buffer, 0, n)
        }
    }

    /// GitHub's /releases list with full release notes is a few hundred KB; the APK is 8 MB.
    private const val MAX_RELEASES_BYTES = 8 * 1024 * 1024
    private const val MAX_APK_BYTES = 200L * 1024 * 1024

    private class TruncatedDownload(message: String) : Exception(message)

    /// Session committed and not yet concluded (2026-10-08); -1 = none. Lets
    /// abandonPending() drop a session stuck on the Android < 12 confirmation.
    @Volatile private var pendingSessionId: Int = -1
    @Volatile private var pendingInstaller: PackageInstaller? = null

    private fun clearPendingSession() {
        pendingSessionId = -1
        pendingInstaller = null
    }

    private fun pendingIntent(context: Context, sessionId: Int): PendingIntent {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // MUTABLE: the installer fills in status extras on this intent.
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(
            context, sessionId, Intent(INSTALL_ACTION).setPackage(context.packageName), flags
        )
    }

    private var receiverRegistered = false

    @Synchronized
    private fun registerResultReceiver(context: Context) {
        if (receiverRegistered) return
        ContextCompat.registerReceiver(
            context.applicationContext,
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    when (val status = intent.getIntExtra(
                        PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE
                    )) {
                        PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                            // Pre-Android-12 (and whenever the system insists): the user
                            // has to confirm on the TV. 0.26.1 (#41): no blind launch from
                            // this receiver any more. Started from here the dialog flashed
                            // and vanished on a TCL (Android 11), and on a Xiaomi projector
                            // (Android 6, MIUI installer) the system cancelled it before it
                            // drew: INSTALL_CANCELED_BY_USER. In both cases this app's own
                            // overlay was still on screen and the caller had no visible
                            // window. The service takes every popup down and launches the
                            // dialog from MainActivity (startActivityForResult) instead.
                            @Suppress("DEPRECATION")
                            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                            pendingConfirm = confirm
                            resetConfirmDiagnostics()
                            runCatching { onPendingUserAction?.invoke() }
                            // Keep `installing` set: the flow is still in progress.
                        }
                        PackageInstaller.STATUS_SUCCESS -> {
                            Log.i(LOG_TAG, "Update installed")
                            noteConfirmOutcome("installed")
                            clearPendingSession()
                            pendingConfirm = null
                            installStartedAt.set(0)
                            resetProgress()
                        }
                        else -> {
                            val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                            lastError = "install status $status: $msg"
                            Log.w(LOG_TAG, lastError!!)
                            noteConfirmOutcome("failed: status $status: $msg")
                            clearPendingSession()
                            pendingConfirm = null
                            installStartedAt.set(0)
                            resetProgress()
                            runCatching { onInstallFailed?.invoke(lastError!!) }
                        }
                    }
                }
            },
            IntentFilter(INSTALL_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    /// Semantic-version comparison: "0.10.0" is newer than "0.9.0", and since 0.32.0 a release
    /// is newer than its own pre-releases ("0.32.0" > "0.32.0-beta.2" > "0.32.0-beta.1"; also
    /// PEP 440 style "1.32.0b1" for ha-pipup). Before, the suffix was ignored or read as a
    /// fourth number, so a tester on 0.32.0-beta.1 never got 0.32.0. Build metadata (`+…`)
    /// is ignored; an unparsable candidate is never newer, an unparsable current is 0.0.0.
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parseVersion(candidate) ?: return false
        val b = parseVersion(current) ?: ParsedVersion(emptyList(), emptyList())
        return compareParsed(a, b) > 0
    }

    internal data class ParsedVersion(val core: List<Int>, val pre: List<String>)

    private val VERSION = Regex("^[vV]?(\\d+(?:\\.\\d+)*)(.*)$")

    /// "v0.32.0-beta.1+abc" -> core [0, 32, 0], pre [beta, 1]; null without a leading number.
    internal fun parseVersion(v: String): ParsedVersion? {
        val m = VERSION.matchEntire(v.trim().substringBefore('+')) ?: return null
        val core = m.groupValues[1].split('.').map { it.toInt() }
        val rest = m.groupValues[2].trimStart('-', '.', '_')
        val pre = if (rest.isEmpty()) emptyList() else rest.split('.', '-')
        return ParsedVersion(core, pre)
    }

    /// Numbers first (missing parts count as 0); with equal numbers a release beats any
    /// pre-release, and pre-releases compare identifier by identifier (semver 11.4).
    internal fun compareParsed(a: ParsedVersion, b: ParsedVersion): Int {
        for (i in 0 until maxOf(a.core.size, b.core.size)) {
            val x = a.core.getOrElse(i) { 0 }
            val y = b.core.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        if (a.pre.isEmpty() || b.pre.isEmpty()) return b.pre.size.coerceAtMost(1) - a.pre.size.coerceAtMost(1)
        for (i in 0 until minOf(a.pre.size, b.pre.size)) {
            val x = a.pre[i]
            val y = b.pre[i]
            val xn = x.toIntOrNull()
            val yn = y.toIntOrNull()
            val c = when {
                xn != null && yn != null -> xn.compareTo(yn)
                xn != null -> -1 // numeric identifiers rank below alphanumeric ones
                yn != null -> 1
                else -> x.compareTo(y)
            }
            if (c != 0) return c
        }
        return a.pre.size.compareTo(b.pre.size)
    }

    /// Strip the PEM armour and whitespace and decode the base64 body to DER. The decoder is
    /// passed in so unit tests (plain JVM, no android.util.Base64) can use java.util.Base64.
    internal fun pemToDer(pem: String, decode: (String) -> ByteArray): ByteArray =
        decode(
            pem.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("-----") }
                .joinToString("")
        )

    /// ISRG Root X1 (Let's Encrypt), self-signed, valid until 2035-06-04. Public root
    /// certificate, verified against the published SHA-256 fingerprint
    /// 96:BC:EC:06:26:49:76:F3:74:60:77:9A:CF:28:C5:A7:CF:E8:A3:C0:AA:E1:1A:8F:FC:EE:05:C0:BD:DF:08:C6.
    internal const val ISRG_ROOT_X1_PEM = """
-----BEGIN CERTIFICATE-----
MIIFazCCA1OgAwIBAgIRAIIQz7DSQONZRGPgu2OCiwAwDQYJKoZIhvcNAQELBQAw
TzELMAkGA1UEBhMCVVMxKTAnBgNVBAoTIEludGVybmV0IFNlY3VyaXR5IFJlc2Vh
cmNoIEdyb3VwMRUwEwYDVQQDEwxJU1JHIFJvb3QgWDEwHhcNMTUwNjA0MTEwNDM4
WhcNMzUwNjA0MTEwNDM4WjBPMQswCQYDVQQGEwJVUzEpMCcGA1UEChMgSW50ZXJu
ZXQgU2VjdXJpdHkgUmVzZWFyY2ggR3JvdXAxFTATBgNVBAMTDElTUkcgUm9vdCBY
MTCCAiIwDQYJKoZIhvcNAQEBBQADggIPADCCAgoCggIBAK3oJHP0FDfzm54rVygc
h77ct984kIxuPOZXoHj3dcKi/vVqbvYATyjb3miGbESTtrFj/RQSa78f0uoxmyF+
0TM8ukj13Xnfs7j/EvEhmkvBioZxaUpmZmyPfjxwv60pIgbz5MDmgK7iS4+3mX6U
A5/TR5d8mUgjU+g4rk8Kb4Mu0UlXjIB0ttov0DiNewNwIRt18jA8+o+u3dpjq+sW
T8KOEUt+zwvo/7V3LvSye0rgTBIlDHCNAymg4VMk7BPZ7hm/ELNKjD+Jo2FR3qyH
B5T0Y3HsLuJvW5iB4YlcNHlsdu87kGJ55tukmi8mxdAQ4Q7e2RCOFvu396j3x+UC
B5iPNgiV5+I3lg02dZ77DnKxHZu8A/lJBdiB3QW0KtZB6awBdpUKD9jf1b0SHzUv
KBds0pjBqAlkd25HN7rOrFleaJ1/ctaJxQZBKT5ZPt0m9STJEadao0xAH0ahmbWn
OlFuhjuefXKnEgV4We0+UXgVCwOPjdAvBbI+e0ocS3MFEvzG6uBQE3xDk3SzynTn
jh8BCNAw1FtxNrQHusEwMFxIt4I7mKZ9YIqioymCzLq9gwQbooMDQaHWBfEbwrbw
qHyGO0aoSCqI3Haadr8faqU9GY/rOPNk3sgrDQoo//fb4hVC1CLQJ13hef4Y53CI
rU7m2Ys6xt0nUW7/vGT1M0NPAgMBAAGjQjBAMA4GA1UdDwEB/wQEAwIBBjAPBgNV
HRMBAf8EBTADAQH/MB0GA1UdDgQWBBR5tFnme7bl5AFzgAiIyBpY9umbbjANBgkq
hkiG9w0BAQsFAAOCAgEAVR9YqbyyqFDQDLHYGmkgJykIrGF1XIpu+ILlaS/V9lZL
ubhzEFnTIZd+50xx+7LSYK05qAvqFyFWhfFQDlnrzuBZ6brJFe+GnY+EgPbk6ZGQ
3BebYhtF8GaV0nxvwuo77x/Py9auJ/GpsMiu/X1+mvoiBOv/2X/qkSsisRcOj/KK
NFtY2PwByVS5uCbMiogziUwthDyC3+6WVwW6LLv3xLfHTjuCvjHIInNzktHCgKQ5
ORAzI4JMPJ+GslWYHb4phowim57iaztXOoJwTdwJx4nLCgdNbOhdjsnvzqvHu7Ur
TkXWStAmzOVyyghqpZXjFaH3pO3JLF+l+/+sKAIuvtd7u+Nxe5AW0wdeRlN8NwdC
jNPElpzVmbUq4JUagEiuTDkHzsxHpFKVK7q4+63SM1N95R1NbdWhscdCb+ZAJzVc
oyi3B43njTOQ5yOf+1CceWxG1bQVs5ZufpsMljq4Ui0/1lvh+wjChP4kqKOJ2qxq
4RgqsahDYVvTH9w7jXbyLeiNdd8XM2w9U/t7y0Ff/9yi0GE44Za4rF2LN9d11TPA
mRGunUHBcnWEvgJBQl9nJEiU0Zsnvgc/ubhPgXRR4Xq37Z0j4r7g1SgEEzwxA57d
emyPxgcYxn/eR44/KJ4EBs+lVDR3veyJm+kXQ99b21/+jh5Xos1AnX5iItreGCc=
-----END CERTIFICATE-----
"""
}
