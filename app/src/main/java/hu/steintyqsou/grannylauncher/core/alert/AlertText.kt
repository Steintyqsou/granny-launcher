package hu.steintyqsou.grannylauncher.core.alert

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Egy bekövetkezett esemény, amiről üzenet megy.
 *
 * @param percent akkumulátor-százalék, ha az eseményhez tartozik
 * @param detail rövid kiegészítés (hívó száma, rádiós gomb neve) — üresen nincs
 */
data class AlertNotice(
    val event: AlertEvent,
    val atMillis: Long,
    val percent: Int? = null,
    val detail: String = "",
)

/**
 * Az üzenet szövege, normál és kompakt alakban, magyarul és angolul.
 *
 * Itt és nem a `strings.xml`-ben, mert a háttérből (szolgáltatás, fogadó)
 * küldött üzenet nyelve a launcher beállított nyelve, nem a rendszeré — és
 * így a formátum eszköz nélkül is tesztelhető.
 *
 * A kompakt alak gépi feldolgozásra is alkalmas, és ÁLLANDÓ:
 * `[név ]KÓD[ részlet] ÓÓ:PP`, például `Nagyi AM 18% 14:32`. A részlet egy
 * szó (százalék vagy szám), szóköz nélkül.
 */
object AlertText {

    fun title(event: AlertEvent, english: Boolean): String =
        if (english) EN.getValue(event) else HU.getValue(event)

    fun groupTitle(group: AlertEvent.Group, english: Boolean): String = when (group) {
        AlertEvent.Group.BATTERY -> if (english) "Battery and charging" else "Akkumulátor és töltés"
        AlertEvent.Group.BRIDGE -> if (english) "Radio bridge" else "Rádiós híd"
        AlertEvent.Group.CALLS -> if (english) "Help and calls" else "Segítségkérés és hívás"
        AlertEvent.Group.PHONE -> if (english) "Phone and network" else "Telefon és hálózat"
        AlertEvent.Group.SECURITY -> if (english) "Protection" else "Védelem"
        AlertEvent.Group.SYSTEM -> if (english) "Other" else "Egyéb"
    }

    fun format(
        notice: AlertNotice,
        compact: Boolean,
        english: Boolean,
        deviceName: String,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val time = SimpleDateFormat("HH:mm", Locale.ROOT).apply { this.timeZone = timeZone }
            .format(Date(notice.atMillis))
        val name = deviceName.trim()
        val detail = buildList {
            notice.percent?.let { add("$it%") }
            if (notice.detail.isNotBlank()) add(notice.detail.trim())
        }
        return if (compact) {
            buildList {
                if (name.isNotEmpty()) add(name.replace(' ', '_'))
                add(notice.event.code(english))
                detail.forEach { add(it.replace(' ', '_')) }
                add(time)
            }.joinToString(" ")
        } else {
            val head = if (name.isNotEmpty()) "$name: " else ""
            val tail = if (detail.isEmpty()) "" else " (" + detail.joinToString(", ") + ")"
            "$head${title(notice.event, english)}$tail – $time"
        }
    }

    private val HU: Map<AlertEvent, String> = mapOf(
        AlertEvent.BATTERY_LOW to "Az akkumulátor merül",
        AlertEvent.BATTERY_CRITICAL to "Az akkumulátor majdnem lemerült",
        AlertEvent.BATTERY_FULL to "Az akkumulátor feltöltődött",
        AlertEvent.CHARGER_CONNECTED to "Töltőre tették",
        AlertEvent.CHARGER_DISCONNECTED to "Levették a töltőről",
        AlertEvent.BRIDGE_LOST to "Nincs jel a rádiós hídtól",
        AlertEvent.BRIDGE_RESTORED to "A rádiós híd jele visszatért",
        AlertEvent.BRIDGE_POWER_LOST to "A rádiós híd áramot vesztett",
        AlertEvent.BRIDGE_POWER_RESTORED to "A rádiós híd árama visszajött",
        AlertEvent.BRIDGE_BATTERY_LOW to "A rádiós híd akkumulátora merül",
        AlertEvent.BRIDGE_DEFAULTS to "A rádiós híd gyári beállításon van (jelszócsere kell)",
        AlertEvent.SOS_STARTED to "Segítségkérés indult",
        AlertEvent.RADIO_SOS to "Segítségkérés a rádiós gombbal",
        AlertEvent.RADIO_BUTTON to "Megnyomták a rádiós gombot",
        AlertEvent.MISSED_CALL to "Nem fogadott hívás",
        AlertEvent.PHONE_BOOTED to "A telefon újraindult",
        AlertEvent.PHONE_SHUTDOWN to "A telefon kikapcsol",
        AlertEvent.WIFI_LOST to "Megszakadt a Wi-Fi",
        AlertEvent.WIFI_RESTORED to "Visszajött a Wi-Fi",
        AlertEvent.AIRPLANE_ON to "Repülő mód bekapcsolva",
        AlertEvent.AIRPLANE_OFF to "Repülő mód kikapcsolva",
        AlertEvent.GUARD_OFF to "Kikapcsolták az őrzőt",
        AlertEvent.ADMIN_ENTERED to "Belépés admin módba",
        AlertEvent.WRONG_PIN to "Hibás PIN-kód",
        AlertEvent.TEST to "Próbaüzenet",
    )

    private val EN: Map<AlertEvent, String> = mapOf(
        AlertEvent.BATTERY_LOW to "Battery low",
        AlertEvent.BATTERY_CRITICAL to "Battery almost empty",
        AlertEvent.BATTERY_FULL to "Battery fully charged",
        AlertEvent.CHARGER_CONNECTED to "Charger connected",
        AlertEvent.CHARGER_DISCONNECTED to "Charger disconnected",
        AlertEvent.BRIDGE_LOST to "Signal lost from the radio bridge",
        AlertEvent.BRIDGE_RESTORED to "Radio bridge signal restored",
        AlertEvent.BRIDGE_POWER_LOST to "Radio bridge lost power",
        AlertEvent.BRIDGE_POWER_RESTORED to "Radio bridge power restored",
        AlertEvent.BRIDGE_BATTERY_LOW to "Radio bridge battery low",
        AlertEvent.BRIDGE_DEFAULTS to "Radio bridge is on default settings (change the password)",
        AlertEvent.SOS_STARTED to "Help call started",
        AlertEvent.RADIO_SOS to "Help call from the radio button",
        AlertEvent.RADIO_BUTTON to "Radio button pressed",
        AlertEvent.MISSED_CALL to "Missed call",
        AlertEvent.PHONE_BOOTED to "Phone restarted",
        AlertEvent.PHONE_SHUTDOWN to "Phone is shutting down",
        AlertEvent.WIFI_LOST to "Wi-Fi disconnected",
        AlertEvent.WIFI_RESTORED to "Wi-Fi reconnected",
        AlertEvent.AIRPLANE_ON to "Airplane mode on",
        AlertEvent.AIRPLANE_OFF to "Airplane mode off",
        AlertEvent.GUARD_OFF to "The guard was turned off",
        AlertEvent.ADMIN_ENTERED to "Admin mode entered",
        AlertEvent.WRONG_PIN to "Wrong PIN entered",
        AlertEvent.TEST to "Test message",
    )
}

/** Az MQTT-üzenet tartalma: gépi feldolgozásra (pl. Home Assistant) JSON. */
object AlertPayload {

    fun json(notice: AlertNotice, text: String, english: Boolean, deviceName: String): String =
        org.json.JSONObject().apply {
            put("event", notice.event.name)
            put("code", notice.event.code(english))
            put("text", text)
            put("device", deviceName)
            put("time", notice.atMillis)
            notice.percent?.let { put("battery", it) }
            if (notice.detail.isNotBlank()) put("detail", notice.detail)
        }.toString()
}
