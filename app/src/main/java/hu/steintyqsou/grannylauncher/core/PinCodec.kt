package hu.steintyqsou.grannylauncher.core

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * A védett módból kilépő PIN tárolása. Sózott PBKDF2-HMAC-SHA256, kézzel megírva:
 * a `SecretKeyFactory` "PBKDF2WithHmacSHA256" algoritmusa csak API 26-tól van meg,
 * a minSdk viszont 23. A `Mac("HmacSHA256")` API 23-on is elérhető.
 *
 * A kézi implementáció ára, hogy bizonyítani kell — ezért a PinCodecTest az
 * RFC-stílusú PBKDF2-HMAC-SHA256 vektorokhoz méri, nem csak önmagához.
 *
 * Tárolt alak: `pbkdf2$<iteracio>$<sóHex>$<hashHex>`
 */
object PinCodec {

    const val DEFAULT_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BYTES = 32
    private const val PREFIX = "pbkdf2"

    private val HEX = "0123456789abcdef".toCharArray()

    fun hash(pin: String, iterations: Int = DEFAULT_ITERATIONS): String {
        require(pin.isNotEmpty()) { "ures PIN-t nem tarolunk" }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        return encode(iterations, salt, pbkdf2(pin.toCharArray(), salt, iterations, KEY_BYTES))
    }

    /** Hamis minden hibás bemenetre — sosem dob, és sosem enged át rosszat. */
    fun verify(pin: String, stored: String): Boolean {
        // Ures PIN sosem ervenyes - es a HMAC ures kulccsal kivetelt dobna,
        // vagyis enelkul a "PIN nelkul OK" gomb osszeomlast adna, nem elutasitast.
        if (pin.isEmpty()) return false

        val parts = stored.split('$')
        if (parts.size != 4 || parts[0] != PREFIX) return false

        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations <= 0) return false

        val salt = hexToBytes(parts[2]) ?: return false
        val expected = hexToBytes(parts[3]) ?: return false
        if (salt.isEmpty() || expected.isEmpty()) return false

        val actual = pbkdf2(pin.toCharArray(), salt, iterations, expected.size)
        return MessageDigest.isEqual(expected, actual)
    }

    fun encode(iterations: Int, salt: ByteArray, key: ByteArray): String =
        "$PREFIX\$$iterations\$${bytesToHex(salt)}\$${bytesToHex(key)}"

    fun pbkdf2(password: CharArray, salt: ByteArray, iterations: Int, keyBytes: Int): ByteArray {
        // A javax.crypto HmacSHA256 ures kulcsot nem fogad el (a JVM sajat
        // PBEKeySpec-je sem). Sajat, olvashato hibaval utasitjuk el, hogy a hivo
        // ne egy melyen jovo "Empty key"-t kapjon.
        require(password.isNotEmpty()) { "a jelszo ne legyen ures" }
        require(iterations > 0) { "az iteracioszam legyen pozitiv, kapott: $iterations" }
        require(keyBytes > 0) { "a kulcshossz legyen pozitiv, kapott: $keyBytes" }

        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(password.concatToString().toByteArray(Charsets.UTF_8), "HmacSHA256"))
        }
        val hLen = mac.macLength
        val out = ByteArray(keyBytes)
        var filled = 0
        var block = 1

        while (filled < keyBytes) {
            // U1 = PRF(P, S || INT_32_BE(i)) — a blokkszamlalo 1-tol indul es
            // big-endian. Barmelyiket elrontva a kimenet ugyanolyan hihetoen
            // nez ki, csak nem egyezik semmilyen mas PBKDF2-implementacioval.
            mac.update(salt)
            mac.update(byteArrayOf(
                (block ushr 24).toByte(),
                (block ushr 16).toByte(),
                (block ushr 8).toByte(),
                block.toByte(),
            ))
            var u = mac.doFinal()
            val t = u.copyOf()

            repeat(iterations - 1) {
                u = mac.doFinal(u)
                for (k in 0 until hLen) t[k] = (t[k].toInt() xor u[k].toInt()).toByte()
            }

            val take = minOf(hLen, keyBytes - filled)
            System.arraycopy(t, 0, out, filled, take)
            filled += take
            block++
        }
        return out
    }

    fun bytesToHex(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            // A byte Kotlinban elojeles: 0x80 int-te alakitva -128. Az `and 0xFF`
            // nelkul "ffffff80" lenne belole, es a hash csendben hasznalhatatlan.
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = HEX[v ushr 4]
            chars[i * 2 + 1] = HEX[v and 0x0F]
        }
        return String(chars)
    }

    /** Null, ha a bemenet nem érvényes hex — a hívó ebből tudja, hogy elutasítson. */
    fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
