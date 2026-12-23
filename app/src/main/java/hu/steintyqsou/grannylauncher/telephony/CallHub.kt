package hu.steintyqsou.grannylauncher.telephony

import hu.steintyqsou.grannylauncher.core.CallPhase

/**
 * A hívás állapotának egyetlen kijelölt forrása a felület felé.
 *
 * Két forrás van, és a pontosabb nyer:
 *  - **[CallCenter]** — ha a launcher az alapértelmezett telefon-alkalmazás.
 *    Tudja, hogy a másik fél mikor vette fel, és a kicsengést megkülönbözteti a
 *    beszélgetéstől.
 *  - **[CallState]** — tartalék `PhoneStateListener`-ből. Kimenő hívásnál nem
 *    tudja a felvétel pillanatát: az Android `OFFHOOK`-ja már a tárcsázáskor
 *    bekapcsol. Bejövő hívásnál viszont pontos.
 *
 * A tartalék azért marad benne, mert az alapértelmezett telefon-app szerepét a
 * felhasználó vagy egy rendszerfrissítés bármikor elveheti — a launchernek
 * akkor is működnie kell, csak kevesebbet tudva.
 */
object CallHub {

    data class Snapshot(
        val phase: CallPhase = CallPhase.IDLE,
        val number: String = "",
        /** A hálózat által küldött név, ha van. */
        val callerName: String = "",
        val connectTimeMillis: Long = 0L,
        val speakerOn: Boolean = false,
        /** Igaz, ha a pontos forrásból jön — ilyenkor a vonalidő megbízható. */
        val precise: Boolean = false,
    )

    private val listeners = mutableSetOf<(Snapshot) -> Unit>()

    val current: Snapshot
        get() = if (CallCenter.isInControl) fromCenter() else fromFallback()

    private val centerListener: (CallCenter.Snapshot) -> Unit = { publish() }
    private val fallbackListener: (CallState.Snapshot) -> Unit = { publish() }

    @Synchronized
    fun addListener(listener: (Snapshot) -> Unit) {
        if (listeners.isEmpty()) {
            CallCenter.addListener(centerListener)
            CallState.addListener(fallbackListener)
        }
        listeners.add(listener)
        listener(current)
    }

    @Synchronized
    fun removeListener(listener: (Snapshot) -> Unit) {
        listeners.remove(listener)
        if (listeners.isEmpty()) {
            CallCenter.removeListener(centerListener)
            CallState.removeListener(fallbackListener)
        }
    }

    private fun publish() {
        val snapshot = current
        listeners.toList().forEach { it(snapshot) }
    }

    private fun fromCenter(): Snapshot = CallCenter.current.let {
        Snapshot(it.phase, it.number, it.callerName, it.connectTimeMillis, it.speakerOn, true)
    }

    private fun fromFallback(): Snapshot = CallState.current.let {
        Snapshot(
            phase = when (it.phase) {
                CallState.Phase.RINGING -> CallPhase.RINGING
                CallState.Phase.ACTIVE -> CallPhase.ACTIVE
                CallState.Phase.IDLE -> CallPhase.IDLE
            },
            number = it.number,
            // A tartalek nem tudja, mikor vettek fel; a legjobb, amit adhat, az
            // az elso OFFHOOK ideje - ezt a felulet `precise = false`-bol tudja.
            connectTimeMillis = it.activeSinceWallClock,
            precise = false,
        )
    }
}
