/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package nl.rogro82.pipup

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.fasterxml.jackson.databind.JsonNode
import nl.rogro82.pipup.Utils.getIpAddress
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private val mHandler = Handler(Looper.getMainLooper())

    /// last rendered permission state; the panel is only rebuilt when it changes
    private var mPermissionSignature: String? = null
    private val mRefresh = object : Runnable {
        override fun run() {
            refreshStatus()
            refreshPermissions()
            mHandler.postDelayed(this, REFRESH_INTERVAL_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // savedInstanceState: a recreated status screen still carries the tap that once opened it
        if (savedInstanceState == null && showStartPopup(intent)) return
        setContentView(R.layout.activity_main)

        // start service in foreground

        val textViewConnection = findViewById<TextView>(R.id.textViewConnection)
        val textViewServerAddress = findViewById<TextView>(R.id.textViewServerAddress)

        when(val ipAddress = getIpAddress()) {
            is String -> {
                textViewConnection.setText(R.string.server_running)
                textViewServerAddress.apply {
                    visibility = View.VISIBLE
                    text = resources.getString(
                        R.string.server_address,
                        ipAddress,
                        PiPupService.SERVER_PORT
                    )
                }
            }
            else -> {
                textViewConnection.setText(R.string.no_network_connection)
                textViewServerAddress.visibility = View.INVISIBLE
            }
        }


        val serviceIntent = Intent(this, PiPupService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        handleConfirmInstall(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        // not while an install confirmation is open: finishing would lose its result
        if (!mConfirmOnly && showStartPopup(intent)) return
        handleConfirmInstall(intent)
    }

    /// 1.4.0 (#115): a tap on the icon opens the start popup, if one is saved (LauncherPopup).
    /// This screen closes, so Back or a dismissed popup leads to the home screen.
    private fun showStartPopup(intent: Intent?): Boolean {
        if (!LauncherPopup.opensPopup(this, intent)) return false
        val service = Intent(this, PiPupService::class.java).setAction(PiPupService.ACTION_SHOW_LAUNCHER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service)
        else startService(service)
        finish()
        return true
    }

    /// Opened only to launch the pending install confirmation; closes again afterwards.
    private var mConfirmOnly = false

    /// 0.26.1 (#41): the service opens this Activity to give the system's install
    /// confirmation a visible, foreground caller - started from a service or receiver it
    /// vanished (TCL, Android 11) or was cancelled by the system before it drew (Xiaomi,
    /// Android 6, MIUI installer). startActivityForResult also returns the dialog's own
    /// result, which lands in /state.update.confirmLaunch next to the installer's verdict.
    /// No FLAG_ACTIVITY_NEW_TASK on the confirm intent: that would make the result arrive
    /// immediately as CANCELED instead of when the dialog closes.
    private fun handleConfirmInstall(intent: Intent?) {
        if (intent?.action != PiPupService.ACTION_CONFIRM_INSTALL) return
        val confirm = UpdateManager.pendingConfirm
        if (confirm == null) {
            android.util.Log.w(LOG_TAG, "Install confirmation requested but nothing is pending")
            return
        }
        mConfirmOnly = true
        try {
            startActivityForResult(Intent(confirm), REQ_INSTALL_CONFIRM)
            UpdateManager.noteConfirmLaunched("foreground-activity")
        } catch (ex: Throwable) {
            android.util.Log.e(LOG_TAG, "Cannot show install prompt from MainActivity", ex)
            UpdateManager.noteConfirmLaunchFailed("foreground-activity", ex.message)
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_INSTALL_CONFIRM) return
        UpdateManager.noteConfirmActivityResult(resultCode)
        android.util.Log.i(LOG_TAG, "Install confirmation closed: ${UpdateManager.confirmActivityResult}")
        // Back to whatever the TV was showing; the installer finishes (or reports) on its own.
        if (mConfirmOnly) finish()
    }

    override fun onResume() {
        super.onResume()
        // A visible window is what makes the fix buttons work at all: it is one of the
        // exemptions from the background-activity-launch restriction, and on a TV without
        // the overlay permission it is the only one available.
        Permissions.onActivityResumed()
        mHandler.post(mRefresh)
    }

    override fun onPause() {
        super.onPause()
        Permissions.onActivityPaused()
        mHandler.removeCallbacks(mRefresh)
    }

    /// Permission panel: the one class of failure that looks like success from the
    /// outside. Without the overlay permission every /notify is answered with 200 and
    /// nothing appears on screen, and `adb install -r` silently resets it again.
    ///
    /// So this screen - the only one someone with a remote can reach - shows the actual
    /// state of each grant and, where the device has a screen for it, a button that goes
    /// straight there. Where it has none (Fire OS answers those intents with do-nothing
    /// CTS placeholders) it prints the adb command instead of a button that does nothing.
    ///
    /// Rebuilt on every refresh, so a permission granted elsewhere - by adb, or from
    /// Home Assistant - turns green here within two seconds.
    private fun refreshPermissions() {
        val panel = findViewById<LinearLayout>(R.id.permissionsPanel) ?: return

        // Required grants first (missing = a real problem, shown loud), then screen
        // on/off as ONE calm line: it is optional, so it must never look like an error.
        // Field feedback drove this - a TV without the power grants showed a permanent
        // yellow MISSING with a Fix button, and its owner understandably kept pressing it.
        data class Row(
            val label: String, val ok: Boolean, val optional: Boolean,
            val why: Int?, val fixKey: String?, val adb: String?
        )

        val rows = buildList {
            val overlay = Permissions.granted(this@MainActivity, Permissions.KEY_OVERLAY) == true
            val overlayBlocked = !overlay && Permissions.opBlocked(this@MainActivity, Permissions.KEY_OVERLAY)
            add(Row(
                getString(R.string.permission_overlay), overlay, false,
                if (overlay) null
                else if (overlayBlocked) R.string.permission_overlay_blocked
                else R.string.permission_overlay_why,
                Permissions.KEY_OVERLAY.takeIf { !overlay && canFix(it) },
                Permissions.adbCommand(Permissions.KEY_OVERLAY).takeIf { !overlay }
            ))
            val install = Permissions.granted(this@MainActivity, Permissions.KEY_INSTALL) == true
            if (!install) {
                // A device-blocked op (errored/ignored, e.g. TCL) has a settings screen
                // that will not stick, so drop the Fix button and show only the adb
                // command with a "device blocks this" explanation.
                val installBlocked = Permissions.opBlocked(this@MainActivity, Permissions.KEY_INSTALL)
                add(Row(
                    getString(R.string.permission_install),
                    false, false,
                    if (installBlocked) R.string.permission_install_blocked
                    else R.string.permission_install_why,
                    Permissions.KEY_INSTALL.takeIf { canFix(it) },
                    Permissions.adbCommand(Permissions.KEY_INSTALL)
                ))
            }
            val method = PowerController.sleepMethod(this@MainActivity)
            if (method != null) {
                add(Row(getString(R.string.permission_power_set, method), true, true, null, null, null))
            } else {
                // whichever route has a real screen on this device; adb otherwise
                val fixKey = listOf(Permissions.KEY_ADMIN, Permissions.KEY_ACCESSIBILITY)
                    .firstOrNull { canFix(it) }
                add(Row(
                    getString(R.string.permission_power), false, true,
                    R.string.permission_power_why, fixKey,
                    if (fixKey == null) Permissions.adbCommand(Permissions.KEY_ADMIN) else null
                ))
            }
            // 1.5.0 (#94): the grants that were adb-only, with a Fix button where the device has
            // a screen for them. Optional, so never yellow: popups work without them. No row
            // where the device cannot have it (null).
            fun optionalRow(key: String, label: Int, why: Int, find: Int) {
                val ok = Permissions.granted(this@MainActivity, key) ?: return
                val fixKey = key.takeIf { !ok && canFix(it) }
                add(Row(
                    if (ok) getString(R.string.permission_line_ok, getString(label)) else getString(label),
                    ok, true,
                    when { ok -> null; fixKey != null -> find; else -> why }, fixKey,
                    if (!ok && fixKey == null) Permissions.adbCommand(key) else null
                ))
            }
            optionalRow(Permissions.KEY_MEDIA, R.string.permission_media,
                R.string.permission_media_why, R.string.permission_media_find)
            optionalRow(Permissions.KEY_USAGE, R.string.permission_usage,
                R.string.permission_usage_why, R.string.permission_usage_find)
            // Android 13+: a runtime prompt, which this visible activity may show itself
            Permissions.granted(this@MainActivity, Permissions.KEY_NOTIFICATIONS)?.let { ok ->
                add(Row(
                    if (ok) getString(R.string.permission_line_ok, getString(R.string.permission_notifications))
                    else getString(R.string.permission_notifications),
                    ok, true,
                    if (ok) null else R.string.permission_notifications_why,
                    Permissions.KEY_NOTIFICATIONS.takeIf { !ok && it !in mFixFailed },
                    if (ok) null else Permissions.adbCommand(Permissions.KEY_NOTIFICATIONS)
                ))
            }
        }

        // Cheap redraw guard: rebuilding every 2s would fight the DPAD for focus.
        val signature = rows.joinToString("|") { "${it.label}${it.ok}${it.fixKey}${it.why}" }
        if (signature == mPermissionSignature) return
        mPermissionSignature = signature

        panel.removeAllViews()
        rows.forEach { row ->
            panel.addView(permissionRow(row.label, row.ok, row.optional, row.why, row.fixKey, row.adb))
        }
    }

    private fun canFix(key: String): Boolean =
        key !in mFixFailed && Permissions.fixIntent(this, key) != null

    private fun permissionRow(
        label: String, ok: Boolean, optional: Boolean,
        why: Int?, fixKey: String?, adb: String?
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            setPadding(0, 10, 0, 10)
        }

        row.addView(TextView(this).apply {
            text = when {
                ok -> if (optional) label else getString(R.string.permission_line_ok, label)
                optional -> getString(R.string.permission_line_optional, label)
                else -> getString(R.string.permission_line_missing, label)
            }
            // 10-foot UI: field feedback called the old 14sp "very difficult to see"
            textSize = 18f
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            setTextColor(resources.getColor(when {
                ok -> R.color.ok
                optional -> R.color.neutral   // optional-and-absent is information, not alarm
                else -> R.color.warning
            }))
            if (!ok && !optional) setTypeface(typeface, android.graphics.Typeface.BOLD)
        })

        if (why != null) row.addView(TextView(this).apply {
            text = getString(why)
            textSize = 15f
            gravity = android.view.Gravity.CENTER_HORIZONTAL
        })

        if (fixKey != null) {
            row.addView(
                Button(this).apply {
                    text = getString(R.string.permission_fix)
                    isFocusable = true
                    setOnClickListener {
                        if (fixKey == Permissions.KEY_NOTIFICATIONS) requestNotificationPermission()
                        else if (!Permissions.launchFix(this@MainActivity, fixKey)) fixFailed(fixKey)
                    }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL }
            )
        } else if (adb != null) {
            // no screen on this device: the command is the only honest answer
            row.addView(TextView(this).apply {
                text = adb
                textSize = 14f
                gravity = android.view.Gravity.CENTER_HORIZONTAL
                setTextColor(resources.getColor(R.color.ok))
            })
        }
        return row
    }

    /// Never a press that visibly does nothing: from now on the row shows the adb command
    /// instead of the button, until this screen is opened anew.
    private val mFixFailed = mutableSetOf<String>()

    private fun fixFailed(key: String) {
        mFixFailed.add(key)
        refreshPermissions()
    }

    /// Android 13+ (1.5.0, #94): the one permission that is a prompt, not a settings screen.
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        try {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFICATIONS)
        } catch (ex: Throwable) {
            android.util.Log.e(LOG_TAG, "Cannot ask for the notification permission: ${ex.message}")
            fixFailed(Permissions.KEY_NOTIFICATIONS)
        }
    }

    /// After two refusals Android answers "denied" without showing anything: only then is
    /// there something to say. An empty result means the prompt was interrupted.
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_NOTIFICATIONS || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val denied = grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_DENIED
        if (denied && !shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS))
            fixFailed(Permissions.KEY_NOTIFICATIONS)
    }

    /// Live status block below the server address. Fetched from the service's own
    /// /state endpoint over loopback: it is the exact same JSON Home Assistant sees,
    /// so what this screen shows is by definition what integrations get — no second
    /// code path that can drift.
    private fun refreshStatus() {
        Thread {
            val text = try {
                val conn = URL("http://127.0.0.1:${PiPupService.SERVER_PORT}/state")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 1000
                conn.readTimeout = 1000
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                formatStatus(Json.readTree(body))
            } catch (_: Throwable) {
                getString(R.string.status_service_unreachable)
            }
            runOnUiThread {
                findViewById<TextView>(R.id.textViewStatus)?.text = text
            }
        }.start()
    }

    private fun formatStatus(s: JsonNode): String {
        val sb = StringBuilder()

        sb.append("v").append(s.path("version").asText("?"))
        sb.append("  •  popups: ").append(s.path("popupsShown").asLong(0))
        sb.append("  •  up: ").append(formatDuration(s.path("uptime").asLong(0)))

        // Companion-integration line, straight from the same /state JSON HA sees.
        val hp = s.path("haPipup")
        if (hp.isObject) {
            val rec = hp.path("recommended").takeIf { it.isTextual }?.asText()
            val conn = hp.path("connected").takeIf { it.isTextual }?.asText()
            val min = hp.path("minimum").takeIf { it.isTextual }?.asText()
            when {
                conn != null && min != null && UpdateManager.isNewer(min, conn) ->
                    getString(R.string.status_ha_pipup_too_old, conn, min)
                conn != null && rec != null && UpdateManager.isNewer(rec, conn) ->
                    getString(R.string.status_ha_pipup_behind, conn, rec)
                conn != null -> getString(R.string.status_ha_pipup_ok, conn)
                rec != null -> getString(R.string.status_ha_pipup_recommended, rec)
                else -> null
            }?.let { sb.append("\n").append(it) }
        }

        val last = s.path("lastPopup")
        if (last.isObject) {
            sb.append("\n\n").append(getString(R.string.status_last_popup))
                .append(" (").append(formatDuration(last.path("secondsAgo").asLong(0)))
                .append(" ago)\n")

            val parts = mutableListOf<String>()
            last.path("id").takeIf { it.isTextual }?.let { parts.add("id=${it.asText()}") }
            parts.add(last.path("position").asText("?"))
            parts.add(
                if (last.path("indefinite").asBoolean(false)) "∞"
                else "${last.path("duration").asInt(0)}s"
            )
            val media = last.path("media")
            if (media.isObject) {
                val dims = if (media.has("height"))
                    "${media.path("width").asInt()}×${media.path("height").asInt()}"
                else "${media.path("width").asInt()}w"
                parts.add("${media.path("type").asText()} $dims")
                when (last.path("muted").asBoolean(false)) {
                    true -> parts.add("muted")
                    false -> if (!last.path("muted").isNull) parts.add("sound")
                }
            }
            if (last.path("tts").asBoolean(false)) parts.add("tts")
            last.path("buttons").asInt(0).takeIf { it > 0 }?.let { parts.add("$it btn") }

            sb.append(parts.joinToString("  •  "))
        } else {
            sb.append("\n\n").append(getString(R.string.status_no_popups_yet))
        }

        return sb.toString()
    }

    private fun formatDuration(seconds: Long): String = when {
        seconds < 60 -> "${seconds}s"
        seconds < 3600 -> "${seconds / 60}m"
        seconds < 86400 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
        else -> "${seconds / 86400}d ${(seconds % 86400) / 3600}h"
    }

    companion object {
        const val REFRESH_INTERVAL_MS = 2000L
        private const val LOG_TAG = "PiPup"
        private const val REQ_INSTALL_CONFIRM = 4101
        private const val REQ_NOTIFICATIONS = 4102
    }
}
