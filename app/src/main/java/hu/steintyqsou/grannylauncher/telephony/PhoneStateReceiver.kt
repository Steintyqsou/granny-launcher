package hu.steintyqsou.grannylauncher.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.telephony.TelephonyManager

/**
 * Hívásállapot-figyelő. A launcher ebből tudja, mikor kell a bejövő hívás
 * képernyőt mutatni, és mikor kell visszatérni a kezdőlapra.
 *
 * A hívó számát az EXTRA_INCOMING_NUMBER hozza; API 29-től ehhez a READ_CALL_LOG
 * is kell, API 28-on a READ_PHONE_STATE elég. Ha nincs meg, a szám üres marad —
 * ilyenkor "Ismeretlen szám" látszik, de a hívás fogadható.
 */
class PhoneStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()

        CallState.update(
            when (state) {
                TelephonyManager.EXTRA_STATE_RINGING -> CallState.Phase.RINGING
                TelephonyManager.EXTRA_STATE_OFFHOOK -> CallState.Phase.ACTIVE
                else -> CallState.Phase.IDLE
            },
            number,
        )
    }
}

/**
 * A hívás pillanatnyi állapota, egy helyen.
 *
 * Azért `object` és nem a ViewModelben él, mert a broadcast akkor is megérkezik,
 * amikor a launcher képernyője nincs előtérben — ilyenkor nincs ViewModel, amibe
 * írni lehetne.
 */
object CallState {

    enum class Phase { IDLE, RINGING, ACTIVE }

    data class Snapshot(
        val phase: Phase = Phase.IDLE,
        val number: String = "",
        /**
         * Mikor jött létre a vonal (`SystemClock.elapsedRealtime()`), vagy 0.
         *
         * Szándékosan nem `currentTimeMillis`: a hálózati óraigazítás menet
         * közben visszaugorhat, és a hívás ideje negatívba fordulna.
         */
        val activeSinceElapsed: Long = 0L,
        /** Ugyanaz rendszeróra szerint, hogy a felület egységesen számolhasson. */
        val activeSinceWallClock: Long = 0L,
    )

    @Volatile
    var current: Snapshot = Snapshot()
        private set

    private val listeners = mutableSetOf<(Snapshot) -> Unit>()

    @Synchronized
    fun update(phase: Phase, number: String) {
        // A csengesbol erkezo szamot megorizzuk: az OFFHOOK esemeny mar nem hozza.
        // A szamot a csengeskor kapjuk meg (ha egyaltalan); az OFFHOOK esemeny
        // mar nem hozza, ezert atmentjuk. Ures szammal a kepernyo "Ismeretlen
        // szam"-ot ir - ez nem hiba, hanem az, amit a rendszer megenged.
        val kept = if (number.isNotEmpty()) number else current.number
        // A kezdo idobelyeg csak az ELSO ACTIVE-nal all be: minden tovabbi
        // ACTIVE ertesitesnel ujraindulna a szamlalo.
        val kezdet = when {
            phase != Phase.ACTIVE -> 0L
            current.activeSinceElapsed != 0L -> current.activeSinceElapsed
            else -> SystemClock.elapsedRealtime()
        }
        val fali = when {
            phase != Phase.ACTIVE -> 0L
            current.activeSinceWallClock != 0L -> current.activeSinceWallClock
            else -> System.currentTimeMillis()
        }
        current = Snapshot(phase, if (phase == Phase.IDLE) "" else kept, kezdet, fali)
        listeners.toList().forEach { it(current) }
    }

    @Synchronized
    fun addListener(listener: (Snapshot) -> Unit) {
        listeners.add(listener)
        listener(current)
    }

    @Synchronized
    fun removeListener(listener: (Snapshot) -> Unit) {
        listeners.remove(listener)
    }
}
