package hu.steintyqsou.grannylauncher.radio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Az akkumulátor-korlátozás (Doze) alóli mentesség.
 *
 * Az ébrentartó zár a processzort ébren tartja, de a mély alvásban (Doze) a
 * rendszer a HÁLÓZATOT is felfüggeszti a nem mentesített appoknak. Olyankor a
 * híd hiába küld: a csomag meg sem érkezik — kivétel és napló nélkül.
 *
 * A mentességet a felhasználó adja meg, egy rendszer-párbeszédben; ezt az app
 * nem tudja és nem is akarja megkerülni. A [isExempt] a TÉNYLEGES állapotot
 * mondja meg, hogy a képernyő ne állítson valótlant.
 */
object BatteryOptimization {

    fun isExempt(context: Context): Boolean {
        val power = ContextCompat.getSystemService(context, PowerManager::class.java) ?: return false
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** A rendszer kérdése: „mentesüljön az app?" A választás a felhasználóé. */
    fun requestIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(Uri.parse("package:${context.packageName}"))
}
