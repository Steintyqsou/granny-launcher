package hu.steintyqsou.grannylauncher.core.alert

import java.io.ByteArrayOutputStream

/**
 * A minimális MQTT 3.1.1 kliens csomagjai: CONNECT, PUBLISH (QoS 1), DISCONNECT.
 *
 * Saját, mert egy riasztáshoz csak ennyi kell: csatlakozás, egy üzenet,
 * bontás. Egy teljes klienskönyvtár (állandó kapcsolat, feliratkozás,
 * újracsatlakozás) itt fölösleges függőség és fölösleges akkuhasználat lenne.
 * A formátum: OASIS MQTT 3.1.1, 3. fejezet.
 */
object MqttPackets {

    const val CONNACK = 0x20
    const val PUBACK = 0x40

    fun connect(clientId: String, username: String, password: String, keepAliveSeconds: Int = 30): ByteArray {
        val body = ByteArrayOutputStream()
        body.writeUtf("MQTT")
        body.write(4) // protokoll szint: 3.1.1
        var flags = 0x02 // tiszta munkamenet
        if (username.isNotEmpty()) flags = flags or 0x80
        if (username.isNotEmpty() && password.isNotEmpty()) flags = flags or 0x40
        body.write(flags)
        body.write(keepAliveSeconds shr 8 and 0xFF)
        body.write(keepAliveSeconds and 0xFF)
        body.writeUtf(clientId)
        if (username.isNotEmpty()) body.writeUtf(username)
        if (username.isNotEmpty() && password.isNotEmpty()) body.writeUtf(password)
        return packet(0x10, body.toByteArray())
    }

    fun publish(topic: String, payload: ByteArray, packetId: Int, retain: Boolean): ByteArray {
        require(packetId in 1..0xFFFF) { "packetId: $packetId" }
        val body = ByteArrayOutputStream()
        body.writeUtf(topic)
        body.write(packetId shr 8 and 0xFF)
        body.write(packetId and 0xFF)
        body.write(payload)
        // 0x30 = PUBLISH, 0x02 = QoS 1, 0x01 = retain
        return packet(0x30 or 0x02 or (if (retain) 0x01 else 0), body.toByteArray())
    }

    fun disconnect(): ByteArray = byteArrayOf(0xE0.toByte(), 0)

    /**
     * A CONNACK visszatérési kódja (0 = elfogadva), vagy null, ha a csomag nem
     * CONNACK. 1–5: protokoll, azonosító, szerver, felhasználó/jelszó, jogosultság.
     */
    fun connackCode(bytes: ByteArray): Int? {
        if (bytes.size < 4 || (bytes[0].toInt() and 0xF0) != CONNACK || bytes[1].toInt() != 2) return null
        return bytes[3].toInt() and 0xFF
    }

    /** Igaz, ha ez a [packetId]-hoz tartozó PUBACK. */
    fun isPubAck(bytes: ByteArray, packetId: Int): Boolean =
        bytes.size >= 4 && (bytes[0].toInt() and 0xF0) == PUBACK && bytes[1].toInt() == 2 &&
            ((bytes[2].toInt() and 0xFF) shl 8 or (bytes[3].toInt() and 0xFF)) == packetId

    /** A „hátralévő hossz" mező (1–4 bájt, 7 bites csoportok). */
    fun remainingLength(length: Int): ByteArray {
        require(length in 0..268_435_455)
        val out = ByteArrayOutputStream()
        var x = length
        do {
            var digit = x % 128
            x /= 128
            if (x > 0) digit = digit or 0x80
            out.write(digit)
        } while (x > 0)
        return out.toByteArray()
    }

    private fun packet(header: Int, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(header)
        out.write(remainingLength(body.size))
        out.write(body)
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeUtf(text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size <= 0xFFFF)
        write(bytes.size shr 8 and 0xFF)
        write(bytes.size and 0xFF)
        write(bytes)
    }
}
