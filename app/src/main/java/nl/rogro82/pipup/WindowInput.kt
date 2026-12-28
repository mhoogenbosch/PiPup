package nl.rogro82.pipup

import android.os.Build
import android.view.WindowManager

/// Whether a popup takes the touches inside its window. With buttons it always does. Without, `touch`
/// decides; unset, it takes them from Android 8 on and lets them through below (TYPE_SYSTEM_ALERT
/// there swallowed the remote's keys as well, reported on Android 6).
internal fun takesTouches(popup: PopupProps, sdk: Int): Boolean =
    popup.buttons.isNotEmpty() || (popup.touch ?: (sdk >= Build.VERSION_CODES.O))

/// Whether this device can hand a touch on a popup to the app behind it at no cost to the picture.
/// Up to Android 11 it can. Since Android 12 the system only passes a touch through another app's
/// overlay when the window is see-through enough, and Android 13+ cuts the alpha of such a window
/// itself, so there it is only worth it with a touch screen; a TV keeps its popups solid.
internal fun canPassTouches(sdk: Int, hasTouchscreen: Boolean): Boolean =
    sdk < Build.VERSION_CODES.S || hasTouchscreen

/// Window flags that decide what input a popup takes. With buttons it takes focus and the touches
/// inside its own bounds; without, it never takes keys. FLAG_NOT_FOCUSABLE alone still swallows
/// every touch inside the window, transparent parts too: [passTouches] adds FLAG_NOT_TOUCHABLE.
internal fun inputFlags(hasButtons: Boolean, passTouches: Boolean): Int = when {
    hasButtons -> WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    passTouches -> WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    else -> WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
}
