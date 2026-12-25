package nl.rogro82.pipup

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle

/// The launcher icon must be a short-lived Activity: MainActivity can already exist
/// behind Android Home after an Arcane popup was dismissed, so it may receive no new
/// intent or lifecycle callback when the icon is tapped.
class ArcaneLauncherActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val home = PiPupService.arcaneHomeUrl(this)
        if (home.isNullOrBlank() || Permissions.granted(this, Permissions.KEY_OVERLAY) != true) {
            startActivity(Intent(this, MainActivity::class.java).setAction(PiPupService.ACTION_OPEN_SETTINGS))
            finish()
            return
        }

        val serviceIntent = Intent(this, PiPupService::class.java)
            .setAction(PiPupService.ACTION_SHOW_ARCANE_HOME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(serviceIntent)
        else startService(serviceIntent)

        // The launcher tap has already brought PiPup's task to the foreground. Put the
        // entire task behind Android Home before this no-history Activity finishes; an
        // explicit HOME intent can otherwise be followed by PiPup's old MainActivity.
        moveTaskToBack(true)
        finish()
    }
}