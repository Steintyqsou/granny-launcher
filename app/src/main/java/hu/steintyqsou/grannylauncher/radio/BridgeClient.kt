package hu.steintyqsou.grannylauncher.radio

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import hu.steintyqsou.grannylauncher.core.BridgeStatus
import hu.steintyqsou.grannylauncher.core.RadioMessage
import hu.steintyqsou.grannylauncher.core.RadioPacketParser
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

/**
 * A híd beállító képernyőjének hálózata: keresés és állapot. (A beállítás
 * a híd weboldalán megy: [hu.steintyqsou.grannylauncher.ui.BridgeWebFragment].)
 *
 * Saját, rövid életű socketről megy (nem a figyelő szolgáltatáséról): a híd a
 * `PING`-re a küldő portjára válaszol. Blokkol — csak
 * háttérszálról hívható.
 */
class BridgeClient(private val context: Context) {

    /** Hidak keresése az aktuális hálózaton: szórt `PING`, a pongokat gyűjtjük. */
    fun discover(port: Int, timeoutMs: Int = DISCOVER_MS): List<BridgeStatus> = withMulticast {
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 300
                val ping = "PING".toByteArray()
                val targets = listOf(InetAddress.getByName("255.255.255.255"), InetAddress.getByName(AP_ADDRESS))
                val found = LinkedHashMap<String, BridgeStatus>()
                val deadline = System.currentTimeMillis() + timeoutMs
                var nextSend = 0L
                val buffer = ByteArray(1500)
                while (System.currentTimeMillis() < deadline) {
                    if (System.currentTimeMillis() >= nextSend) {
                        targets.forEach { t -> runCatching { socket.send(DatagramPacket(ping, ping.size, t, port)) } }
                        nextSend = System.currentTimeMillis() + 700
                    }
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (e: SocketTimeoutException) {
                        continue
                    }
                    val source = packet.address?.hostAddress.orEmpty()
                    val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val msg = RadioPacketParser.parse(text, System.currentTimeMillis(), source)
                    if (msg is RadioMessage.Pong) {
                        found[source] = msg.status ?: v1Status(source)
                    }
                }
                found.values.toList()
            }
        }.onFailure { Log.w(TAG, "keresés hiba: ${it.message}") }.getOrDefault(emptyList())
    }

    /** Egy híd állapota. `null`, ha nem válaszolt. */
    fun query(address: String, port: Int): BridgeStatus? {
        val target = resolve(address) ?: return null
        return runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 700
                repeat(TRIES) {
                    send(socket, "PING", target, port)
                    val msg = receive(socket, target) ?: return@repeat
                    if (msg is RadioMessage.Pong) return@use msg.status ?: v1Status(target.hostAddress.orEmpty())
                }
                null
            }
        }.onFailure { Log.w(TAG, "állapot hiba: ${it.message}") }.getOrNull()
    }

    private fun send(socket: DatagramSocket, text: String, to: InetAddress, port: Int) {
        val data = text.toByteArray(Charsets.UTF_8)
        socket.send(DatagramPacket(data, data.size, to, port))
    }

    /** Egy csomag a megadott hídtól; idegen csomagot átlépünk. `null` időtúllépésnél. */
    private fun receive(socket: DatagramSocket, from: InetAddress): RadioMessage? {
        val buffer = ByteArray(1500)
        val deadline = System.currentTimeMillis() + socket.soTimeout
        while (System.currentTimeMillis() < deadline) {
            val packet = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(packet)
            } catch (e: SocketTimeoutException) {
                return null
            }
            if (packet.address != from) continue
            val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
            return RadioPacketParser.parse(text, System.currentTimeMillis(), from.hostAddress.orEmpty()) ?: continue
        }
        return null
    }

    private fun resolve(address: String): InetAddress? {
        val name = address.trim().ifEmpty { AP_ADDRESS }
        return withMulticast { BridgeAddress.resolve(name) }
    }

    /** mDNS-hez és szórt kereséshez a Wi-Fi-nek ébren kell továbbítania a csoportcsomagokat. */
    private fun <T> withMulticast(block: () -> T): T {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = wifi?.createMulticastLock("grannylauncher:bridge")?.apply { setReferenceCounted(false) }
        return try {
            runCatching { lock?.acquire() }
            block()
        } finally {
            runCatching { if (lock?.isHeld == true) lock.release() }
        }
    }

    /** A régi (v1) firmware: csak annyit tudunk, hogy válaszol. */
    private fun v1Status(source: String) = BridgeStatus(
        firmware = 1, defaults = false, mode = "ap", ssid = "", rssi = null, name = "",
        host = "", uptimeMs = 0, source = source,
    )

    companion object {
        private const val TAG = "BridgeClient"
        private const val TRIES = 3
        private const val DISCOVER_MS = 3_000

        /** A híd saját hozzáférési pontjának címe. */
        const val AP_ADDRESS = "192.168.4.1"
    }
}
