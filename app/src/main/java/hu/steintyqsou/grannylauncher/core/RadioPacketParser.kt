package hu.steintyqsou.grannylauncher.core

import org.json.JSONException
import org.json.JSONObject

/**
 * A híd UDP-csomagjainak értelmezése.
 *
 * A bemenet IDEGEN: a portra bárki küldhet bármit, aki ugyanazon a Wi-Fi-n van.
 * Ezért minden mező ellenőrzött, és ami nem stimmel, azt eldobjuk (`null`) —
 * egy hibás csomag nem indíthat hívást.
 *
 * A protokollt a hídhoz tartozó referencia írja le:
 * `{"type":"rf","seq":12,"code":1234567,"bits":24,"protocol":1,...}`
 */
object RadioPacketParser {

    const val MAX_BITS = 64

    fun parse(text: String, receivedAtMs: Long, source: String): RadioMessage? {
        val trimmed = text.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
        val json = try {
            JSONObject(trimmed)
        } catch (e: JSONException) {
            return null
        }

        return when (json.optString("type")) {
            "rf" -> parseCode(json, receivedAtMs, source)
            "hb" -> RadioMessage.Heartbeat(json.optLong("uptime", 0), source, json.optInt("defaults", 0) == 1)
            // A pong a PING-re jön, CÍMZETTEN: alvó kijelzőnél is megérkezik,
            // ezért ez a kapcsolat élő jele (a szórt életjel ilyenkor elveszhet).
            "pong" -> RadioMessage.Pong(source, parseStatus(json, source))
            // A "sent", "err" a hidnak szol, nem nekunk; az ismeretlen
            // tipus pedig idegen forgalom.
            else -> null
        }
    }

    private fun parseCode(json: JSONObject, receivedAtMs: Long, source: String): RadioMessage? {
        if (!json.has("code")) return null
        val code = json.optLong("code", -1)
        // A 0 nem ervenyes kod: a vevo zajra is adhat nullat, es arra hivni
        // pontosan az a veletlen muvelet lenne, ami ellen az egesz vedelem van.
        if (code <= 0) return null
        val bits = json.optInt("bits", 0)
        if (bits !in 1..MAX_BITS) return null
        val protocol = json.optInt("protocol", 1)
        if (protocol < 1) return null
        return RadioMessage.Code(
            RadioPacket(
                code = code,
                bits = bits,
                protocol = protocol,
                receivedAtMs = receivedAtMs,
                source = source,
                seq = json.optLong("seq", -1),
            )
        )
    }

    /** v1 firmware-nél (nincs `fw`) nincs állapot: csak az életjel számít. */
    private fun parseStatus(json: JSONObject, source: String): BridgeStatus? {
        if (!json.has("fw")) return null
        return BridgeStatus(
            firmware = json.optInt("fw", 1),
            defaults = json.optInt("defaults", 0) == 1,
            mode = json.optString("mode", "ap"),
            ssid = json.optString("ssid").take(64),
            rssi = json.optInt("rssi", 0).takeIf { it < 0 },
            name = json.optString("name").take(32),
            host = json.optString("host").take(64),
            apSsid = json.optString("apssid").take(64).ifBlank { "RF-Bridge" },
            uptimeMs = json.optLong("uptime", 0),
            source = source,
        )
    }
}
