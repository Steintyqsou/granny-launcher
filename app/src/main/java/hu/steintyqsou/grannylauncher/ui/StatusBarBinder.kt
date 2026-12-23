package hu.steintyqsou.grannylauncher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.SignalStrength
import android.telephony.TelephonyManager
import android.view.View
import hu.steintyqsou.grannylauncher.core.SignalLevel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.BatteryLevel
import hu.steintyqsou.grannylauncher.core.ClockFormat
import android.widget.TextView
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.databinding.ViewStatusBarBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.TimeZone

/**
 * A felső sáv (óra + akku) minden képernyőn.
 *
 * Először csak a kezdőlap töltötte ki, a többi képernyőn üres csík maradt — a
 * hiba csak eszközön látszott, mert a szerkesztő előnézete a `tools:text`-et
 * mutatja. Ezért van most egy helyen, és minden képernyő ezt hívja.
 */
object StatusBarBinder {

    fun bind(binding: ViewStatusBarBinding, owner: LifecycleOwner, context: Context) {
        bind(binding.statusClock, binding.statusInfo, owner, context)
        bindNetwork(binding, owner, context)
    }

    /**
     * Térerő és Wi-Fi. Ötmásodpercenként olvassuk ki, nem figyelővel: a sáv
     * minden képernyőn ott van, és a figyelők fel-le kapcsolgatása több hibát
     * hozna, mint amennyit egy ritka lekérdezés ér.
     */
    private fun bindNetwork(binding: ViewStatusBarBinding, owner: LifecycleOwner, context: Context) {
        val color = binding.statusInfo.currentTextColor
        val wifi = WifiDrawable(color)
        val signal = SignalBarsDrawable(color)
        binding.statusWifi.setImageDrawable(wifi)
        binding.statusSignal.setImageDrawable(signal)
        val legacy = LegacySignal(context)

        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = legacy.start()
            override fun onStop(owner: LifecycleOwner) = legacy.stop()
        })

        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val wifiLevel = wifiLevel(context)
                    binding.statusWifi.visibility = if (wifiLevel != null) View.VISIBLE else View.GONE
                    if (wifiLevel != null) wifi.bars = wifiLevel

                    val cellLevel = cellLevel(context, legacy)
                    binding.statusSignal.visibility = if (cellLevel != null) View.VISIBLE else View.GONE
                    if (cellLevel != null) signal.bars = cellLevel

                    binding.statusBridge.visibility = if (bridgeMissing(context)) View.VISIBLE else View.GONE
                    delay(NETWORK_POLL_MS)
                }
            }
        }
    }

    /** Bekapcsolt híd, de nem jelentkezik: a felső sávban ikon jelzi. */
    private fun bridgeMissing(context: Context): Boolean = runCatching {
        hu.steintyqsou.grannylauncher.data.LauncherPreferences(context).read().bridgeEnabled &&
            !hu.steintyqsou.grannylauncher.core.RadioProbe.isAlive(
                hu.steintyqsou.grannylauncher.radio.RadioHub.lastHeartbeatMs,
                System.currentTimeMillis(),
            )
    }.getOrDefault(false)

    /** A Wi-Fi fokozata, vagy `null`, ha a telefon nem Wi-Fin van. */
    private fun wifiLevel(context: Context): Int? = runCatching {
        val connectivity = ContextCompat.getSystemService(context, ConnectivityManager::class.java)
            ?: return null
        val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        SignalLevel.wifiLevel(wifi?.connectionInfo?.rssi ?: Int.MIN_VALUE)
    }.getOrNull()

    /** A mobil térerő fokozata, vagy `null`, ha nincs használható SIM. */
    private fun cellLevel(context: Context, legacy: LegacySignal): Int? = runCatching {
        val telephony = ContextCompat.getSystemService(context, TelephonyManager::class.java)
            ?: return null
        if (telephony.simState != TelephonyManager.SIM_STATE_READY) return null
        SignalLevel.clamp(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) telephony.signalStrength?.level ?: 0
            else legacy.level
        )
    }.getOrNull()

    /**
     * Android 9 előtt a térerőt csak figyelővel lehet megkapni; utána a
     * fenti lekérdezés elég, és ez semmit nem csinál.
     */
    private class LegacySignal(private val context: Context) {
        var level = 0
            private set

        @Suppress("DEPRECATION")
        private val listener = object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onSignalStrengthsChanged(strength: SignalStrength?) {
                level = strength?.level ?: 0
            }
        }

        @Suppress("DEPRECATION")
        fun start() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return
            runCatching {
                ContextCompat.getSystemService(context, TelephonyManager::class.java)
                    ?.listen(listener, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS)
            }
        }

        @Suppress("DEPRECATION")
        fun stop() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return
            runCatching {
                ContextCompat.getSystemService(context, TelephonyManager::class.java)
                    ?.listen(listener, PhoneStateListener.LISTEN_NONE)
            }
        }
    }

    private const val NETWORK_POLL_MS = 5_000L

    /**
     * Ugyanaz két szabadon elhelyezett mezőre.
     *
     * A zárképernyő nem a vékony felső sávot használja: ott az óra a kép
     * közepén, nagyban áll — az a képernyő pont arra való, hogy a nagyi
     * ránézzen. A logika viszont EGY helyen marad, különben az egyik óra
     * előbb-utóbb megállna, és az senkinek nem tűnne fel.
     */
    fun bind(clock: TextView, info: TextView, owner: LifecycleOwner, context: Context) {
        // A sav sajat szinet megjegyezzuk: kepernyonkent mas (halvany a felso
        // savban, vilagosabb a zarkepernyon), es a figyelmeztetes utan ide kell
        // visszaallni. Beegetett szinnel az egyik kepernyo elszinezodne.
        val normalColor = info.currentTextColor
        val lowColor = ContextCompat.getColor(context, R.color.sos)

        val battery = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                val percent = BatteryLevel.percentOf(level, scale) ?: return
                val charging = BatteryLevel.isCharging(
                    intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
                )
                val warn = BatteryLevel.warns(percent, charging)
                info.text = context.getString(
                    if (warn) R.string.battery_low else R.string.battery_label,
                    percent,
                )
                val color = if (warn) lowColor else normalColor
                info.setTextColor(color)
                showPlug(info, charging, color)
            }
        }

        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                context.registerReceiver(battery, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }

            override fun onStop(owner: LifecycleOwner) {
                // Regisztralatlan receiver leiratkozasa kivetelt dob; a kettos
                // leallas (nezet + fragment) itt valos lehetoseg.
                runCatching { context.unregisterReceiver(battery) }
            }
        })

        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val now = System.currentTimeMillis()
                    clock.text = ClockFormat.time(now, TimeZone.getDefault())
                    delay(ClockFormat.millisUntilNextMinute(now))
                }
            }
        }
    }

    /**
     * Töltés közben konnektor-villa a százalék előtt. A mérete a betűméretet
     * követi: a felső sávban kicsi, a zárképernyőn a nagy szám mellett nagy.
     */
    private fun showPlug(info: TextView, charging: Boolean, color: Int) {
        if (!charging) {
            info.setCompoundDrawablesRelative(null, null, null, null)
            return
        }
        val plug = ContextCompat.getDrawable(info.context, R.drawable.ic_plug)?.mutate() ?: return
        val size = info.textSize.toInt()
        plug.setBounds(0, 0, size, size)
        plug.setTint(color)
        info.compoundDrawablePadding = size / 4
        info.setCompoundDrawablesRelative(plug, null, null, null)
    }
}
