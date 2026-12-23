package hu.steintyqsou.grannylauncher.ui

import android.view.View
import hu.steintyqsou.grannylauncher.core.LauncherSettings

/**
 * Hogyan kell megnyomni egy gombot ebben a launcherben.
 *
 * Ez az egész alkalmazásra vonatkozik, nem csak a kezdőlapra: ha a felhasználó
 * bekapcsolja a hosszú gombnyomás módot, akkor MINDEN gomb nyomva tartásra
 * indul. Két külön szabály — koppintás itt, nyomva tartás ott — pont azt a
 * bizonytalanságot okozná, ami ellen a moód létezik.
 */
data class PressMode(
    val longPress: Boolean = false,
    val millis: Long = LauncherSettings.DEFAULT_LONG_PRESS_MS,
) {
    companion object {
        val TAP = PressMode(longPress = false)

        fun of(settings: LauncherSettings) = PressMode(
            longPress = settings.longPressMode,
            millis = settings.longPressMillis,
        )
    }
}

/**
 * A nézet bekötése a beállított módon.
 *
 * Hosszú gombnyomás módban a koppintás szándékosan nem csinál SEMMIT: ha
 * koppintásra is elindulna, a mód nem védene semmitől.
 */
fun View.onPress(mode: PressMode, action: () -> Unit) {
    if (mode.longPress) {
        HoldDetector.attach(this, mode.millis) { action() }
        setOnClickListener { }
    } else {
        setOnTouchListener(null)
        setOnClickListener { action() }
    }
}
