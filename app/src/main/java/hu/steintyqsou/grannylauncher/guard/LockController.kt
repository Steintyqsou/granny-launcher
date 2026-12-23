package hu.steintyqsou.grannylauncher.guard

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import hu.steintyqsou.grannylauncher.core.HomePicker
import hu.steintyqsou.grannylauncher.core.LockPolicy
import hu.steintyqsou.grannylauncher.core.LockState

/**
 * A védett mód a launcher felől. A zárat az őrző ([GuardService]) tartja, a
 * döntési logika a [LockPolicy]-ban és a GuardPolicy-ban van.
 *
 * Rendszergazdai jog NEM kell: a telepítés három
 * rendszerpárbeszéd a telefonon (kezdőképernyő, telefon-app, akadálymentesítés),
 * adb és gyári visszaállítás nélkül.
 *
 * A hiányzó jogosultság állapot, nem esemény: a launcher az őrző nélkül is
 * működik, és a beállításokat a felhasználó szándékosan nyitja meg.
 */
class LockController(private val activity: Activity) {

    val state: LockState
        get() = LockPolicy.stateOf(guardRunning = GuardService.isRunning)

    /** Igaz, ha a zár tényleg él (az őrző fut). */
    fun engageLock(): Boolean {
        LockStatus.setLockEnabled(true)
        return state == LockState.LOCKED
    }

    fun releaseLock() {
        LockStatus.setLockEnabled(false)
    }

    /**
     * A kijelző lekapcsolása — a bekapcsológomb helyett.
     *
     * A készülékről kiszerelték a bekapcsológombot, tehát a képernyőt máshogy
     * kell tudni lealtatni. Rendszergazdai jog nélkül erre az akadálymentesítési
     * `GLOBAL_ACTION_LOCK_SCREEN` az egyetlen út (Android 9-től). Egy „nulla
     * időtúllépés" trükk helyett azért ez, mert az a beállítást írná át, és ott
     * is maradna.
     */
    fun lockScreen(): Boolean = GuardService.instance?.lockScreen() ?: false

    /** Mi vagyunk-e az alapértelmezett kezdőképernyő (a HOME gomb ide hoz-e). */
    fun isDefaultHome(): Boolean {
        val info = activity.packageManager.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)
        return info?.activityInfo?.packageName == activity.packageName
    }

    /** A rendszer kezdőképernyő-választója. A választás a felhasználóé. */
    fun openHomeSettings(): Boolean = open(
        Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    /** Az akadálymentesítési beállítások — itt kapcsolható be az őrző. */
    fun openGuardSettings(): Boolean = open(GuardService.settingsIntent())

    /**
     * Kilépés egy MÁSIK kezdőképernyőre (LineageOS-en ez a Trebuchet).
     *
     * Előbb el kell engedni a zárat, különben az őrző a másik launchert is
     * azonnal visszairányítaná ide — a felhasználó annyit látna, hogy a gomb nem
     * csinál semmit.
     */
    fun exitToSystemLauncher(): Boolean {
        releaseLock()

        val jeloltek = activity.packageManager
            .queryIntentActivities(homeIntent(), 0)
            .map { it.activityInfo.packageName }
        val cel = HomePicker.pick(jeloltek, activity.packageName) ?: return false

        return open(homeIntent().setPackage(cel))
    }

    private fun open(intent: Intent): Boolean =
        runCatching { activity.startActivity(intent); true }
            .onFailure { Log.w(TAG, "nem nyithato meg: ${intent.action}", it) }
            .getOrDefault(false)

    private fun homeIntent(): Intent =
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private companion object {
        const val TAG = "LockController"
    }
}
