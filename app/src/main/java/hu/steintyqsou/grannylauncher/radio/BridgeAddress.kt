package hu.steintyqsou.grannylauncher.radio

import android.util.Log
import hu.steintyqsou.grannylauncher.core.Mdns
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

/**
 * A beállított hídcím feloldása: IP-cím, `.local` név (mDNS) vagy sima DNS-név.
 *
 * Blokkol (legfeljebb pár másodpercig), tehát csak háttérszálról hívható.
 */
object BridgeAddress {

    private const val TAG = "BridgeAddress"
    private const val TRIES = 3
    private const val TIMEOUT_MS = 1_000

    fun resolve(host: String): InetAddress? {
        val name = host.trim()
        if (name.isEmpty()) return null
        if (Mdns.isMdnsName(name)) return resolveMdns(name)
        // IP-cimnel a getByName nem kerdez senkit, csak atalakit; nevnel DNS.
        return runCatching { InetAddress.getByName(name) }
            .onFailure { Log.w(TAG, "nem oldhato fel: $name (${it.message})") }
            .getOrNull()
    }

    private fun resolveMdns(name: String): InetAddress? {
        val group = InetAddress.getByName(Mdns.GROUP)
        return runCatching {
            // Sajat, rovid eletu port: igy a hid a valaszt cimzetten kuldi ide.
            DatagramSocket().use { socket ->
                socket.soTimeout = TIMEOUT_MS
                val buffer = ByteArray(1500)
                repeat(TRIES) { attempt ->
                    val query = Mdns.buildQuery(name, id = attempt + 1)
                    socket.send(DatagramPacket(query, query.size, group, Mdns.PORT))
                    val deadline = System.currentTimeMillis() + TIMEOUT_MS
                    while (System.currentTimeMillis() < deadline) {
                        val packet = DatagramPacket(buffer, buffer.size)
                        try {
                            socket.receive(packet)
                        } catch (e: SocketTimeoutException) {
                            break
                        }
                        Mdns.parseA(packet.data, packet.length, name)?.let { ip ->
                            Log.d(TAG, "$name -> $ip")
                            return@runCatching InetAddress.getByName(ip)
                        }
                    }
                }
                Log.w(TAG, "$name: nem jött mDNS-válasz")
                null
            }
        }.onFailure { Log.w(TAG, "mDNS hiba: ${it.message}") }.getOrNull()
    }
}
