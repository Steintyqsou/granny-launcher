package hu.steintyqsou.grannylauncher.alert

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.core.alert.MqttConfig
import hu.steintyqsou.grannylauncher.core.alert.MqttPackets
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * A három csatorna küldője. Mind BLOKKOL, tehát csak háttérszálról hívható
 * (lásd [AlertCenter]). Mindegyik igazat ad, ha az üzenet biztosan elment —
 * ebből dönt az [AlertCenter] a tartalék csatornáról.
 */
internal object SmsSender {

    /**
     * Közvetlenül az SmsManager-rel, és SZÁNDÉKOSAN nem mentjük az elküldött
     * üzenetek közé: a riasztás a gondozónak szól, nem a nagyi csevegésébe való.
     */
    fun send(context: Context, number: String, text: String): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return runCatching {
            val manager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = manager.divideMessage(text)
            if (parts.size > 1) {
                manager.sendMultipartTextMessage(number, null, parts, null, null)
            } else {
                manager.sendTextMessage(number, null, text, null, null)
            }
            true
        }.getOrDefault(false)
    }
}

object TelegramSender {

    private const val TIMEOUT_MS = 10_000

    /** `getMe` — a token ellenőrzése. A nyers JSON, vagy null hálózati hibánál. */
    fun getMe(token: String): String? = get(token, "getMe")

    /** `getUpdates` — kik írtak a botnak. A nyers JSON, vagy null hálózati hibánál. */
    fun getUpdates(token: String): String? = get(token, "getUpdates")

    private fun get(token: String, method: String): String? = runCatching {
        val conn = URL("https://api.telegram.org/bot$token/$method").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            stream?.bufferedReader()?.use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    /** A Bot API `sendMessage` hívása. Igaz, ha a Telegram `"ok":true`-val válaszolt. */
    fun send(token: String, chatId: String, text: String): Boolean = runCatching {
        val url = URL("https://api.telegram.org/bot$token/sendMessage")
        val body = "chat_id=" + URLEncoder.encode(chatId, "UTF-8") +
            "&text=" + URLEncoder.encode(text, "UTF-8")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val ok = conn.responseCode in 200..299
            ok && conn.inputStream.bufferedReader().use { it.readText() }.contains("\"ok\":true")
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(false)
}

object MqttSender {

    private const val TIMEOUT_MS = 10_000
    private var nextId = 1

    /**
     * Csatlakozás, egy QoS 1 üzenet, bontás. Igaz, ha a bróker PUBACK-kal
     * nyugtázta. TLS-nél a rendszer tanúsítványtára dönt a bróker hitelességéről.
     */
    fun send(config: MqttConfig, clientId: String, payload: String): Boolean = runCatching {
        val socket: Socket = if (config.tls) {
            (SSLSocketFactory.getDefault().createSocket() as SSLSocket)
        } else {
            Socket()
        }
        socket.use { s ->
            s.connect(InetSocketAddress(config.host, config.port), TIMEOUT_MS)
            s.soTimeout = TIMEOUT_MS
            if (s is SSLSocket) s.startHandshake()
            val out = s.getOutputStream()
            val input = s.getInputStream()
            out.write(MqttPackets.connect(clientId, config.username, config.password))
            out.flush()
            if (MqttPackets.connackCode(readPacket(input)) != 0) return@use false
            val id = synchronized(this) { nextId.also { nextId = if (it >= 0xFFFF) 1 else it + 1 } }
            out.write(MqttPackets.publish(config.topic, payload.toByteArray(Charsets.UTF_8), id, config.retain))
            out.flush()
            val acked = MqttPackets.isPubAck(readPacket(input), id)
            runCatching { out.write(MqttPackets.disconnect()); out.flush() }
            acked
        }
    }.getOrDefault(false)

    /** Egy teljes MQTT-csomag beolvasása (fejléc + hossz + tartalom). */
    private fun readPacket(input: InputStream): ByteArray {
        val header = input.read()
        if (header < 0) return ByteArray(0)
        var length = 0
        var multiplier = 1
        val lenBytes = mutableListOf<Byte>()
        do {
            val b = input.read()
            if (b < 0) return ByteArray(0)
            lenBytes += b.toByte()
            length += (b and 0x7F) * multiplier
            multiplier *= 128
        } while (b and 0x80 != 0 && lenBytes.size < 4)
        val body = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(body, read, length - read)
            if (n < 0) break
            read += n
        }
        return byteArrayOf(header.toByte()) + lenBytes.toByteArray() + body
    }
}
