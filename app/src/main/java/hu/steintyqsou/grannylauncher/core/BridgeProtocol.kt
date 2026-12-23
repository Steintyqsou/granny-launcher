package hu.steintyqsou.grannylauncher.core


/**
 * A híd (v2 firmware) állapota, ahogy a `pong` hozza.
 *
 * [defaults]: a híd jelszava még a gyári — ilyenkor bárki, aki a híd Wi-Fi-jén
 * van, átállíthatná. A telefon ezért erőszakosan kéri a cserét (admin módban).
 */
data class BridgeStatus(
    val firmware: Int,
    val defaults: Boolean,
    /** `ap`: a saját hozzáférési pontján; `sta`: otthoni hálózatra csatlakozva. */
    val mode: String,
    val ssid: String,
    val rssi: Int?,
    val name: String,
    /** mDNS gépnév, `.local` nélkül. */
    val host: String,
    /** A híd saját hálózatának neve (alapból `RF-Bridge`). */
    val apSsid: String = "RF-Bridge",
    val uptimeMs: Long,
    val source: String,
) {
    val onHomeNetwork: Boolean get() = mode == "sta"
    val mdnsName: String get() = if (host.isBlank()) "" else "$host.local"
}

/** A telefon → híd parancsok. A beállítás a híd weboldalán megy (lásd esp8266/README.md). */
object BridgeProtocol {

    const val DEFAULT_PASSWORD = "rfbridge123"

    /** A híd beállító oldalának belépő felhasználója (a jelszó: a híd jelszava). */
    const val WEB_USER = "admin"

    fun ack(seq: Long): String = """{"type":"ack","seq":$seq}"""

    /** A beállító oldal címe. Üres cím = a híd saját hálózata. */
    fun webUrl(address: String, english: Boolean): String {
        val host = address.trim().ifEmpty { "192.168.4.1" }
        val shown = if (':' in host && !host.startsWith("[")) "[$host]" else host
        return "http://$shown/" + if (english) "?lang=en" else ""
    }
}

/**
 * Az újraküldött kódok kiszűrése: a híd nyugtáig 300 ms-onként ismétel, és a
 * nyugta is elveszhet. Ugyanaz a sorszám rövid időn belül = ugyanaz a kód.
 */
class RecentSeqs(private val windowMs: Long = 10_000L, private val capacity: Int = 32) {
    private val seen = LinkedHashMap<String, Long>()

    /** Igaz, ha ez a sorszám ÚJ (és innentől ismertnek számít). */
    @Synchronized
    fun firstTime(source: String, seq: Long, nowMs: Long): Boolean {
        seen.entries.removeAll { nowMs - it.value > windowMs }
        val key = "$source#$seq"
        if (key in seen) return false
        seen[key] = nowMs
        while (seen.size > capacity) seen.remove(seen.keys.first())
        return true
    }
}
