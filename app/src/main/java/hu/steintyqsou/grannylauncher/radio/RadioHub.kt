package hu.steintyqsou.grannylauncher.radio

import hu.steintyqsou.grannylauncher.core.RadioPacket

/**
 * A rádiós kódok egyetlen kijelölt helye a folyamatban.
 *
 * Azért `object`, mint a [hu.steintyqsou.grannylauncher.telephony.CallHub]: a
 * kódokat a háttérben futó szolgáltatás veszi, a beállítás-képernyő pedig
 * bármikor megnyílhat és bezárulhat — nincs olyan képernyő, aminek a
 * életciklusához kötni lehetne.
 */
object RadioHub {

    /**
     * Tanuló mód: a beállítás-képernyő nyitva van.
     *
     * Ilyenkor a vett kód **nem hajtódik végre**, csak megjelenik — a
     * felhasználó látja, mit CSINÁLNA, és eldöntheti, módosítja-e. Ez az
     * egyetlen hely, ahol a kód nem cselekszik; mindenhol máshol igen.
     */
    @Volatile
    var learning: Boolean = false

    /** A figyelés állapota, ahogy a képernyő mutatja. */
    sealed class Status {
        object Stopped : Status()
        data class Listening(val port: Int) : Status()
        data class Failed(val reason: String) : Status()
    }

    @Volatile
    var status: Status = Status.Stopped
        private set

    /** Az utoljára vett kód — a képernyő ezzel nyit, ha épp nem jön új. */
    @Volatile
    var lastPacket: RadioPacket? = null
        private set

    /** Mikor jött utoljára életjel a hídtól (`0`, ha még soha). */
    @Volatile
    var lastHeartbeatMs: Long = 0L
        private set

    /** Mikor jött utoljára KÓD (`0`, ha még soha). */
    @Volatile
    var lastCodeMs: Long = 0L
        private set

    /** A híd utolsó ismert állapota (v2 firmware pongjából; `null`, ha még nem jött). */
    @Volatile
    var bridgeStatus: hu.steintyqsou.grannylauncher.core.BridgeStatus? = null
        private set

    /** A híd a legutóbbi csomagja szerint gyári beállításon van. */
    @Volatile
    var bridgeDefaults: Boolean = false
        private set

    private val bridgeListeners = mutableSetOf<() -> Unit>()

    @Synchronized
    fun onBridgeStatus(status: hu.steintyqsou.grannylauncher.core.BridgeStatus) {
        bridgeStatus = status
        setDefaults(status.defaults)
    }

    @Synchronized
    fun setDefaults(defaults: Boolean) {
        val changed = bridgeDefaults != defaults
        bridgeDefaults = defaults
        if (changed) bridgeListeners.toList().forEach { it() }
    }

    @Synchronized
    fun addBridgeListener(listener: () -> Unit) {
        bridgeListeners.add(listener)
    }

    @Synchronized
    fun removeBridgeListener(listener: () -> Unit) {
        bridgeListeners.remove(listener)
    }

    private val listeners = mutableSetOf<(RadioPacket) -> Unit>()
    private val statusListeners = mutableSetOf<(Status) -> Unit>()

    @Synchronized
    fun publish(packet: RadioPacket) {
        lastPacket = packet
        lastCodeMs = packet.receivedAtMs
        listeners.toList().forEach { it(packet) }
    }

    @Synchronized
    fun onHeartbeat(atMs: Long) {
        lastHeartbeatMs = atMs
    }

    @Synchronized
    fun setStatus(next: Status) {
        status = next
        statusListeners.toList().forEach { it(next) }
    }

    @Synchronized
    fun addListener(listener: (RadioPacket) -> Unit) {
        listeners.add(listener)
    }

    @Synchronized
    fun removeListener(listener: (RadioPacket) -> Unit) {
        listeners.remove(listener)
    }

    @Synchronized
    fun addStatusListener(listener: (Status) -> Unit) {
        statusListeners.add(listener)
        listener(status)
    }

    @Synchronized
    fun removeStatusListener(listener: (Status) -> Unit) {
        statusListeners.remove(listener)
    }
}
