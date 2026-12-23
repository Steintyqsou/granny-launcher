package hu.steintyqsou.grannylauncher.core

/**
 * Egy vett rádiókód a hídtól (Wemos D1 + 433 MHz vevő).
 *
 * A híd minden vett kódot egy soros JSON-ként küld UDP-n. Tiszta adat, hogy a
 * feldolgozás készülék nélkül is mérhető legyen.
 */
data class RadioPacket(
    val code: Long,
    val bits: Int,
    val protocol: Int,
    val receivedAtMs: Long,
    val source: String,
    /** A híd sorszáma (`-1`, ha nincs): erre megy a nyugta. */
    val seq: Long = -1,
)

sealed class RadioMessage {
    data class Code(val packet: RadioPacket) : RadioMessage()

    /** A híd 10 másodpercenként jelez, hogy él. Ebből tudjuk, van-e kapcsolat. */
    data class Heartbeat(val uptimeMs: Long, val source: String, val defaults: Boolean = false) : RadioMessage()

    /** Válasz a telefon jelentkezésére (PING). Címzett csomag: alvó kijelzőnél is átjön. */
    data class Pong(val source: String, val status: BridgeStatus? = null) : RadioMessage()

}
