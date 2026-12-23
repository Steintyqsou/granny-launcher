package hu.steintyqsou.grannylauncher.core.alert

import org.json.JSONArray
import org.json.JSONObject

/**
 * Egy gondozó: neki MINDEN bekapcsolt riasztás megy.
 *
 * [delivery] = [Delivery.AUTO]: ha van Telegram (token + chat ID), azon megy
 * minden chat ID-ra; ha egyik sem ment át (nincs net), vagy nincs Telegram,
 * akkor SMS-ben. Egyik mező sem kötelező — ami hiányzik, az a csatorna kimarad.
 */
data class Caregiver(
    val id: String,
    val name: String,
    val phone: String = "",
    val telegramChatIds: List<String> = emptyList(),
    val delivery: Delivery = Delivery.AUTO,
    val enabled: Boolean = true,
) {
    enum class Delivery {
        /** Interneten (Telegram), ha nem megy: SMS. */
        AUTO,

        /** Csak SMS. */
        SMS_ONLY,

        /** Telegram ÉS SMS is. */
        ALL,
    }
}

data class TelegramConfig(
    /** A bot tokenje (`123456:ABC…`), a @BotFather adja. Csak a telefonon tárolódik. */
    val botToken: String = "",
) {
    val usable: Boolean get() = botToken.isNotBlank()
}

data class MqttConfig(
    val enabled: Boolean = false,
    val host: String = "",
    val port: Int = DEFAULT_PORT,
    val tls: Boolean = false,
    val username: String = "",
    val password: String = "",
    val topic: String = DEFAULT_TOPIC,
    /** Megmaradjon-e az utolsó üzenet a brókeren (a később csatlakozó is látja). */
    val retain: Boolean = false,
) {
    val usable: Boolean get() = enabled && host.isNotBlank() && topic.isNotBlank() && port in 1..65535

    companion object {
        const val DEFAULT_PORT = 1883
        const val DEFAULT_TLS_PORT = 8883
        const val DEFAULT_TOPIC = "grannylauncher/alerts"
    }
}

/**
 * A riasztások teljes beállítása.
 *
 * A [compact] alak rövid kódot küld (`AM 18% 14:32`) — lásd [AlertText].
 */
data class AlertConfig(
    val enabled: Boolean = true,
    val events: Set<AlertEvent> = AlertEvent.DEFAULTS,
    val compact: Boolean = false,
    /** A küldő telefon neve az üzenet elején (több nagyi, egy gondozó). Üresen nincs. */
    val deviceName: String = "",
    val lowPercent: Int = DEFAULT_LOW,
    val criticalPercent: Int = DEFAULT_CRITICAL,
    val caregivers: List<Caregiver> = emptyList(),
    val telegram: TelegramConfig = TelegramConfig(),
    val mqtt: MqttConfig = MqttConfig(),
) {
    fun wants(event: AlertEvent): Boolean = enabled && (event == AlertEvent.TEST || event in events)

    /** Van-e egyáltalán kinek szólni. */
    val hasRecipients: Boolean
        get() = caregivers.any { it.enabled } || mqtt.usable

    fun toJson(): String = JSONObject().apply {
        put("enabled", enabled)
        put("events", JSONArray(events.map { it.name }.sorted()))
        put("compact", compact)
        put("deviceName", deviceName)
        put("low", lowPercent)
        put("critical", criticalPercent)
        put("caregivers", JSONArray().apply {
            caregivers.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("phone", c.phone)
                    put("chats", JSONArray(c.telegramChatIds))
                    put("delivery", c.delivery.name)
                    put("enabled", c.enabled)
                })
            }
        })
        put("telegram", JSONObject().put("token", telegram.botToken))
        put("mqtt", JSONObject().apply {
            put("enabled", mqtt.enabled)
            put("host", mqtt.host)
            put("port", mqtt.port)
            put("tls", mqtt.tls)
            put("user", mqtt.username)
            put("pass", mqtt.password)
            put("topic", mqtt.topic)
            put("retain", mqtt.retain)
        })
    }.toString()

    companion object {
        const val DEFAULT_LOW = 20
        const val DEFAULT_CRITICAL = 10

        /** Sérült vagy hiányzó mentésnél az alapbeállítás — a riasztás nem tűnhet el némán. */
        fun fromJson(text: String?): AlertConfig {
            if (text.isNullOrBlank()) return AlertConfig()
            return runCatching {
                val o = JSONObject(text)
                val names = o.optJSONArray("events")
                val events = if (names == null) AlertEvent.DEFAULTS else buildSet {
                    for (i in 0 until names.length()) {
                        runCatching { AlertEvent.valueOf(names.getString(i)) }.getOrNull()?.let(::add)
                    }
                }
                val cg = o.optJSONArray("caregivers") ?: JSONArray()
                val caregivers = (0 until cg.length()).mapNotNull { i ->
                    val c = cg.optJSONObject(i) ?: return@mapNotNull null
                    Caregiver(
                        id = c.optString("id").ifBlank { "c$i" },
                        name = c.optString("name"),
                        phone = c.optString("phone"),
                        telegramChatIds = c.optJSONArray("chats")?.let { a ->
                            (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
                        }.orEmpty(),
                        delivery = runCatching { Caregiver.Delivery.valueOf(c.optString("delivery")) }
                            .getOrDefault(Caregiver.Delivery.AUTO),
                        enabled = c.optBoolean("enabled", true),
                    )
                }
                val t = o.optJSONObject("telegram") ?: JSONObject()
                val m = o.optJSONObject("mqtt") ?: JSONObject()
                val low = o.optInt("low", DEFAULT_LOW).coerceIn(5, 90)
                AlertConfig(
                    enabled = o.optBoolean("enabled", true),
                    events = events,
                    compact = o.optBoolean("compact", false),
                    deviceName = o.optString("deviceName"),
                    lowPercent = low,
                    criticalPercent = o.optInt("critical", DEFAULT_CRITICAL).coerceIn(1, low),
                    caregivers = caregivers,
                    telegram = TelegramConfig(t.optString("token")),
                    mqtt = MqttConfig(
                        enabled = m.optBoolean("enabled", false),
                        host = m.optString("host"),
                        port = m.optInt("port", MqttConfig.DEFAULT_PORT),
                        tls = m.optBoolean("tls", false),
                        username = m.optString("user"),
                        password = m.optString("pass"),
                        topic = m.optString("topic").ifBlank { MqttConfig.DEFAULT_TOPIC },
                        retain = m.optBoolean("retain", false),
                    ),
                )
            }.getOrDefault(AlertConfig())
        }

        /** Új gondozó egyedi azonosítóval. */
        fun newCaregiverId(existing: List<Caregiver>): String {
            var n = existing.size + 1
            while (existing.any { it.id == "c$n" }) n++
            return "c$n"
        }
    }
}

/** Hova megy egy üzenet. */
sealed class AlertTarget {
    data class Sms(val number: String) : AlertTarget()
    data class Telegram(val chatId: String) : AlertTarget()
    object Mqtt : AlertTarget() {
        override fun toString() = "Mqtt"
    }
}

/**
 * Egy kézbesítés: a [targets] mind elmegy; ha EGYIK sem ment át, jön a
 * [fallback] (ha van).
 */
data class AlertDelivery(val targets: List<AlertTarget>, val fallback: AlertTarget? = null) {
    constructor(target: AlertTarget, fallback: AlertTarget? = null) : this(listOf(target), fallback)
}

object AlertRouting {

    /**
     * A kézbesítési terv: gondozónként egy kézbesítés, és az MQTT egyszer (a
     * témát mindenki olvassa, aki feliratkozott). A hiányzó adatú csatorna
     * kimarad, nem hibázik csendben a küldéskor.
     */
    fun plan(config: AlertConfig): List<AlertDelivery> = buildList {
        for (c in config.caregivers.filter { it.enabled }) {
            val sms = c.phone.trim().takeIf { it.isNotEmpty() }?.let { AlertTarget.Sms(it) }
            val tg = if (config.telegram.usable) {
                c.telegramChatIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { AlertTarget.Telegram(it) }
            } else {
                emptyList()
            }
            when (c.delivery) {
                Caregiver.Delivery.AUTO -> when {
                    tg.isNotEmpty() -> add(AlertDelivery(tg, sms))
                    sms != null -> add(AlertDelivery(sms))
                }
                Caregiver.Delivery.SMS_ONLY -> sms?.let { add(AlertDelivery(it)) }
                Caregiver.Delivery.ALL -> {
                    val all = tg + listOfNotNull(sms)
                    if (all.isNotEmpty()) add(AlertDelivery(all))
                }
            }
        }
        if (config.mqtt.usable) add(AlertDelivery(AlertTarget.Mqtt))
    }
}
