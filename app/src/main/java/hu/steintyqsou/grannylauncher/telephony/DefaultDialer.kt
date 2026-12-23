package hu.steintyqsou.grannylauncher.telephony

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Az alapértelmezett telefon-alkalmazás szerepe.
 *
 * Ez a szerep az, ami a pontos hívásállapotot adja: kimenő hívásnál csak így
 * derül ki, mikor vette fel a másik fél. E nélkül az Android `OFFHOOK`-ja már a
 * tárcsázáskor bekapcsol, és a vonalidő a kicsengés alatt indulna.
 */
object DefaultDialer {

    fun isDefault(context: Context): Boolean {
        // Android 10-tol a szerepkezelo a hiteles forras (lasd DefaultSms).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = context.getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                return roles.isRoleHeld(RoleManager.ROLE_DIALER)
            }
        }
        val telecom = ContextCompat.getSystemService(context, TelecomManager::class.java)
        return telecom?.defaultDialerPackage == context.packageName
    }

    /**
     * A rendszer megerősítő párbeszédét nyitja meg. A választás a felhasználóé —
     * ezt az app nem tudja és nem is akarja megkerülni.
     *
     * Védett módban a párbeszéd egy másik csomagé, ezért a hívónak előbb fel kell
     * oldania a zárat; onStart-ban magától visszazár.
     */
    fun requestRole(activity: Activity): Boolean {
        if (isDefault(activity)) return true
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10-tol a regi ACTION_CHANGE_DEFAULT_DIALER nem csinal
                // semmit - a szerepet a RoleManager adja, es csak eredmenyre
                // varo inditassal jon fel a parbeszed.
                val roles = activity.getSystemService(RoleManager::class.java)
                @Suppress("DEPRECATION")
                activity.startActivityForResult(
                    roles.createRequestRoleIntent(RoleManager.ROLE_DIALER),
                    REQUEST_ROLE,
                )
            } else {
                activity.startActivity(
                    Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).putExtra(
                        TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME,
                        activity.packageName,
                    )
                )
            }
            true
        }
            .onFailure { Log.w(TAG, "a telefon-app választó nem nyílt meg", it) }
            .getOrDefault(false)
    }

    private const val TAG = "DefaultDialer"
    private const val REQUEST_ROLE = 4401
}
