package hu.steintyqsou.grannylauncher.alert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.util.Log
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.core.BatteryLevel
import hu.steintyqsou.grannylauncher.core.alert.AlertEvent
import hu.steintyqsou.grannylauncher.core.alert.BatteryWatch
import hu.steintyqsou.grannylauncher.data.LauncherPreferences

/**
 * A telefon állapotának figyelése a riasztásokhoz: akku, töltő, repülő mód,
 * Wi-Fi, kikapcsolás.
 *
 * Ezek az események Android 8 óta NEM jutnak el a manifestben bejegyzett
 * fogadóhoz — futó komponensben kell feliratkozni. A gazdája az őrző
 * ([hu.steintyqsou.grannylauncher.guard.GuardService]), ami bekapcsolás után
 * mindig fut, és a rádió-figyelés. Az [attach] többször is hívható: egyszer
 * iratkozik fel, az alkalmazás-környezeten.
 *
 * Nem fogyaszt: a rendszer akkor szól, ha változás van, mi nem kérdezgetünk.
 */
object DeviceMonitor {

    private const val TAG = "DeviceMonitor"

    @Volatile
    private var attached = false
    private val battery = BatteryWatch()
    private var wifiUp: Boolean? = null

    @Synchronized
    fun attach(context: Context) {
        if (attached) return
        attached = true
        val app = context.applicationContext

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(Intent.ACTION_SHUTDOWN)
        }
        ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        registerWifi(app)
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> onBattery(context, intent)
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> AlertCenter.report(
                    context,
                    if (intent.getBooleanExtra("state", false)) AlertEvent.AIRPLANE_ON else AlertEvent.AIRPLANE_OFF,
                )
                Intent.ACTION_SHUTDOWN -> AlertCenter.report(context, AlertEvent.PHONE_SHUTDOWN, percentNow(context))
            }
        }
    }

    private fun onBattery(context: Context, intent: Intent) {
        val percent = BatteryLevel.percentOf(
            intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
            intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
        ) ?: return
        val plugged = BatteryLevel.isCharging(intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0))
        val config = LauncherPreferences(context).alertConfig
        val events = synchronized(battery) {
            battery.update(percent, plugged, config.lowPercent, config.criticalPercent)
        }
        events.forEach { AlertCenter.report(context, it, percent) }
    }

    /** A jelenlegi töltöttség (a rendszer „ragadós” akku-jelentéséből). */
    fun percentNow(context: Context): Int? {
        val sticky = ContextCompat.registerReceiver(
            context.applicationContext,
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        ) ?: return null
        return BatteryLevel.percentOf(
            sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
            sticky.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
        )
    }

    private fun registerWifi(context: Context) {
        val cm = ContextCompat.getSystemService(context, ConnectivityManager::class.java) ?: return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        // A kiindulo allapot: igy a feliratkozaskori elso jelzes nem "valtozas".
        wifiUp = runCatching {
            cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrNull()
        runCatching {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onWifi(context, true)
                override fun onLost(network: Network) = onWifi(context, false)
            })
        }.onFailure { Log.w(TAG, "Wi-Fi figyelés nem indult: ${it.message}") }
    }

    @Synchronized
    private fun onWifi(context: Context, up: Boolean) {
        val before = wifiUp
        wifiUp = up
        // Az elso jelzes a feliratkozaskori allapot, nem valtozas.
        if (before == null || before == up) return
        AlertCenter.report(context, if (up) AlertEvent.WIFI_RESTORED else AlertEvent.WIFI_LOST)
    }
}

/** Bekapcsolás után: „a telefon újraindult” — és a figyelők felállítása. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        DeviceMonitor.attach(context)
        AlertCenter.report(context, AlertEvent.PHONE_BOOTED, DeviceMonitor.percentNow(context))
    }
}
