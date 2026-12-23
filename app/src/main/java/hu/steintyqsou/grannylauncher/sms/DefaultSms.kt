package hu.steintyqsou.grannylauncher.sms

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.util.Log

/**
 * Az alapértelmezett SMS-alkalmazás szerepe.
 *
 * Ezzel a launcher kapja meg a beérkező SMS-t és MMS-t — és ezzel KELL is
 * elmentenie: a rendszer ilyenkor semmit nem ír be helyettünk, és más
 * üzenetküldő app sem kapja meg az üzenetet. A Play Áruház az SMS-engedélyeket
 * is csak ennek a szerepnek a birtokosának engedi.
 */
object DefaultSms {

    private const val TAG = "DefaultSms"
    private const val REQUEST_ROLE = 4402

    /**
     * Android 10-től a szerepkezelő a hiteles forrás. A régi
     * `getDefaultSmsPackage` ezen a készüléken akkor is üreset adott, amikor
     * a szerep már a miénk volt — az Engedélyek sor így hiányolta, és a
     * mentés is kimaradt volna.
     */
    fun isDefault(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = context.getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_SMS)) {
                return roles.isRoleHeld(RoleManager.ROLE_SMS)
            }
        }
        return Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
    }

    /** A rendszer kérdése; a választás a felhasználóé. */
    fun requestRole(activity: Activity): Boolean {
        if (isDefault(activity)) return true
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roles = activity.getSystemService(RoleManager::class.java)
                @Suppress("DEPRECATION")
                activity.startActivityForResult(
                    roles.createRequestRoleIntent(RoleManager.ROLE_SMS),
                    REQUEST_ROLE,
                )
            } else {
                activity.startActivity(
                    Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                        .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, activity.packageName)
                )
            }
            true
        }.onFailure { Log.w(TAG, "az SMS-app választó nem nyílt meg", it) }.getOrDefault(false)
    }
}
