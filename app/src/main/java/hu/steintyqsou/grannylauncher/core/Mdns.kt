package hu.steintyqsou.grannylauncher.core

import java.util.Locale

/**
 * `.local` nevek feloldása mDNS-sel — a híd címe így név is lehet
 * (`rfconnect.local`), nem csak IP.
 *
 * Miért saját? Android 10-en a rendszer névfeloldója a `.local`-t nem ismeri:
 * az `InetAddress.getByName("rfconnect.local")` egyszerűen hibát ad. Itt csak a
 * csomag összerakása és szétszedése van, hogy eszköz nélkül mérhető legyen; a
 * küldés a [hu.steintyqsou.grannylauncher.radio.BridgeAddress]-ben.
 *
 * A kérdés „egyszeri" (nem az 5353-as portról megy, és a QU bit is be van
 * állítva): a válasz így CÍMZETTEN jön vissza. A szórt (multicast) választ az
 * alvó telefon Wi-Fi-szűrője eldobná.
 */
object Mdns {

    const val GROUP = "224.0.0.251"
    const val PORT = 5353

    private const val TYPE_A = 1
    private const val CLASS_IN = 1
    private const val QU_BIT = 0x8000

    fun isMdnsName(host: String): Boolean =
        host.trim().lowercase(Locale.ROOT).trimEnd('.').endsWith(".local")

    /** Egy A-rekordra vonatkozó kérdés a névre. */
    fun buildQuery(name: String, id: Int = 0): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v ushr 8 and 0xFF); out.write(v and 0xFF) }
        u16(id)          // azonosito
        u16(0)           // jelzok: sima kerdes
        u16(1)           // 1 kerdes
        u16(0); u16(0); u16(0)
        for (label in labels(name)) {
            val bytes = label.toByteArray(Charsets.UTF_8)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
        u16(TYPE_A)
        u16(CLASS_IN or QU_BIT)
        return out.toByteArray()
    }

    /**
     * Az A-rekord címe a válaszból, ha a kérdezett névre szól.
     *
     * @return pl. `"192.168.1.37"`, vagy `null`, ha a csomag nem erre a névre
     *   válaszol, vagy sérült
     */
    fun parseA(packet: ByteArray, length: Int, name: String): String? = runCatching {
        val wanted = labels(name).joinToString(".").lowercase(Locale.ROOT)
        val flags = u16(packet, 2)
        if (flags and 0x8000 == 0) return null          // nem valasz
        val questions = u16(packet, 4)
        val answers = u16(packet, 6) + u16(packet, 8) + u16(packet, 10)
        var pos = 12
        repeat(questions) {
            pos = readName(packet, length, pos).second + 4
        }
        repeat(answers) {
            val (rrName, afterName) = readName(packet, length, pos)
            val type = u16(packet, afterName)
            val rdLength = u16(packet, afterName + 8)
            val rdata = afterName + 10
            if (rdata + rdLength > length) return null
            if (type == TYPE_A && rdLength == 4 && rrName.lowercase(Locale.ROOT) == wanted) {
                return (0 until 4).joinToString(".") { (packet[rdata + it].toInt() and 0xFF).toString() }
            }
            pos = rdata + rdLength
        }
        null
    }.getOrNull()

    private fun labels(name: String): List<String> =
        name.trim().trimEnd('.').split('.').filter { it.isNotEmpty() }

    private fun u16(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 8) or (b[at + 1].toInt() and 0xFF)

    /**
     * Egy név a csomagból, a tömörítő mutatókkal együtt.
     *
     * @return a név és a pozíció KÖZVETLENÜL utána (mutatónál a mutató után)
     */
    private fun readName(b: ByteArray, length: Int, start: Int): Pair<String, Int> {
        val parts = mutableListOf<String>()
        var pos = start
        var end = -1
        var jumps = 0
        while (true) {
            require(pos < length)
            val len = b[pos].toInt() and 0xFF
            when {
                len == 0 -> {
                    if (end < 0) end = pos + 1
                    break
                }
                len and 0xC0 == 0xC0 -> {
                    // Mutato: a nev hatralevo resze maskor mar elhangzott.
                    // Korlat, kulonben egy hurkolt csomag orokre lefoglalna a szalat.
                    require(++jumps < 16)
                    if (end < 0) end = pos + 2
                    pos = ((len and 0x3F) shl 8) or (b[pos + 1].toInt() and 0xFF)
                }
                else -> {
                    require(pos + 1 + len <= length)
                    parts += String(b, pos + 1, len, Charsets.UTF_8)
                    pos += 1 + len
                }
            }
        }
        return parts.joinToString(".") to end
    }
}
