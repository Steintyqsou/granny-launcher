package hu.steintyqsou.grannylauncher.core.alert

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class AlertEventTest {

    @Test
    fun `a kompakt kodok nyelvenkent egyediek`() {
        // A visszafordito alkalmazas ebbol a tablabol dolgozik: ket esemeny
        // ugyanazzal a koddal nem lenne megkulonboztetheto.
        for (english in listOf(false, true)) {
            val codes = AlertEvent.values().map { it.code(english) }
            assertEquals("ismetlodo kod (english=$english): $codes", codes.size, codes.toSet().size)
        }
    }

    @Test
    fun `a kerdezett kodok a megbeszelt alakban vannak`() {
        assertEquals("AM", AlertEvent.BATTERY_LOW.codeHu)
        assertEquals("BL", AlertEvent.BATTERY_LOW.codeEn)
        assertEquals("NJ", AlertEvent.BRIDGE_LOST.codeHu)
        assertEquals("SL", AlertEvent.BRIDGE_LOST.codeEn)
    }

    @Test
    fun `kodbol vissza az esemenyre`() {
        for (event in AlertEvent.values()) {
            assertEquals(event, AlertEvent.fromCode(event.codeHu, english = false))
            assertEquals(event, AlertEvent.fromCode(event.codeEn.lowercase(), english = true))
        }
        assertNull(AlertEvent.fromCode("XX", english = false))
    }

    @Test
    fun `minden esemenynek van szovege mindket nyelven`() {
        for (event in AlertEvent.values()) {
            assertTrue(AlertText.title(event, english = false).isNotBlank())
            assertTrue(AlertText.title(event, english = true).isNotBlank())
        }
    }
}

class AlertTextTest {

    private val utc = TimeZone.getTimeZone("UTC")
    // 2026-12-21 14:32 UTC
    private val at = 1_797_863_520_000L

    @Test
    fun `kompakt alak nevvel, szazalekkal, idovel`() {
        val n = AlertNotice(AlertEvent.BATTERY_LOW, at, percent = 18)
        assertEquals("Nagyi AM 18% 14:32", AlertText.format(n, compact = true, english = false, deviceName = "Nagyi", timeZone = utc))
        assertEquals("BL 18% 14:32", AlertText.format(n, compact = true, english = true, deviceName = "", timeZone = utc))
    }

    @Test
    fun `kompakt alakban a szokoz nem bontja szet a mezoket`() {
        val n = AlertNotice(AlertEvent.MISSED_CALL, at, detail = "+36 30 123")
        assertEquals("Nagyi_mama NH +36_30_123 14:32",
            AlertText.format(n, compact = true, english = false, deviceName = "Nagyi mama", timeZone = utc))
    }

    @Test
    fun `normal alak mondattal`() {
        val n = AlertNotice(AlertEvent.BRIDGE_LOST, at)
        assertEquals("Nagyi: Nincs jel a rádiós hídtól – 14:32",
            AlertText.format(n, compact = false, english = false, deviceName = "Nagyi", timeZone = utc))
        assertEquals("Signal lost from the radio bridge – 14:32",
            AlertText.format(n, compact = false, english = true, deviceName = " ", timeZone = utc))
    }
}

class AlertConfigTest {

    @Test
    fun `mentes es visszaolvasas valtozatlan`() {
        val c = AlertConfig(
            enabled = true,
            events = setOf(AlertEvent.BATTERY_LOW, AlertEvent.RADIO_SOS),
            compact = true,
            deviceName = "Nagyi",
            lowPercent = 25,
            criticalPercent = 8,
            caregivers = listOf(
                Caregiver("c1", "Dani", phone = "+36301234567", telegramChatIds = listOf("123", "-456"), delivery = Caregiver.Delivery.ALL),
                Caregiver("c2", "Anna", phone = "06201112222", enabled = false),
            ),
            telegram = TelegramConfig("123:ABC_def"),
            mqtt = MqttConfig(true, "broker.local", 8883, true, "u", "p", "home/nagyi", retain = true),
        )
        assertEquals(c, AlertConfig.fromJson(c.toJson()))
    }

    @Test
    fun `serult mentesbol az alapbeallitas jon, nem ures`() {
        assertEquals(AlertConfig(), AlertConfig.fromJson("{nem json"))
        assertEquals(AlertEvent.DEFAULTS, AlertConfig.fromJson(null).events)
    }

    @Test
    fun `ertelmetlen kuszobok helyreigazodnak`() {
        val c = AlertConfig.fromJson("""{"low":200,"critical":95}""")
        assertEquals(90, c.lowPercent)
        assertTrue(c.criticalPercent <= c.lowPercent)
    }

    @Test
    fun `a proba mindig megy, a kikapcsolt esemeny nem`() {
        val c = AlertConfig(events = emptySet())
        assertTrue(c.wants(AlertEvent.TEST))
        assertFalse(c.wants(AlertEvent.BATTERY_LOW))
        assertFalse(c.copy(enabled = false).wants(AlertEvent.TEST))
    }
}

class AlertRoutingTest {

    private val tg = TelegramConfig("123:abc")

    @Test
    fun `auto - minden chat ID-ra telegram, tartalek sms`() {
        val c = AlertConfig(
            telegram = tg,
            caregivers = listOf(Caregiver("c1", "A", phone = "111", telegramChatIds = listOf("9", " 10 ", "9", ""))),
        )
        assertEquals(
            listOf(AlertDelivery(listOf(AlertTarget.Telegram("9"), AlertTarget.Telegram("10")), AlertTarget.Sms("111"))),
            AlertRouting.plan(c),
        )
    }

    @Test
    fun `auto token nelkul - sms`() {
        val c = AlertConfig(caregivers = listOf(Caregiver("c1", "A", phone = "111", telegramChatIds = listOf("9"))))
        assertEquals(listOf(AlertDelivery(AlertTarget.Sms("111"))), AlertRouting.plan(c))
    }

    @Test
    fun `auto telefonszam nelkul - telegram tartalek nelkul`() {
        val c = AlertConfig(telegram = tg, caregivers = listOf(Caregiver("c1", "A", telegramChatIds = listOf("9"))))
        assertEquals(listOf(AlertDelivery(AlertTarget.Telegram("9"))), AlertRouting.plan(c))
    }

    @Test
    fun `csak sms - a chat ID-k kimaradnak`() {
        val c = AlertConfig(
            telegram = tg,
            caregivers = listOf(Caregiver("c1", "A", phone = "111", telegramChatIds = listOf("9"), delivery = Caregiver.Delivery.SMS_ONLY)),
        )
        assertEquals(listOf(AlertDelivery(AlertTarget.Sms("111"))), AlertRouting.plan(c))
    }

    @Test
    fun `mindenhova, kikapcsolt gondozo kimarad, mqtt egyszer`() {
        val c = AlertConfig(
            telegram = tg,
            mqtt = MqttConfig(enabled = true, host = "h"),
            caregivers = listOf(
                Caregiver("c1", "A", phone = "111", telegramChatIds = listOf("9"), delivery = Caregiver.Delivery.ALL),
                Caregiver("c2", "B", phone = "222", enabled = false),
            ),
        )
        assertEquals(
            listOf(
                AlertDelivery(listOf(AlertTarget.Telegram("9"), AlertTarget.Sms("111"))),
                AlertDelivery(AlertTarget.Mqtt),
            ),
            AlertRouting.plan(c),
        )
    }

    @Test
    fun `adat nelkuli gondozo nem kerul a tervbe`() {
        val c = AlertConfig(caregivers = listOf(Caregiver("c1", "A")))
        assertTrue(AlertRouting.plan(c).isEmpty())
    }
}

class TelegramParseTest {

    @Test
    fun `getMe - a bot neve, rossz tokennel null`() {
        assertEquals("@nagyi_bot", TelegramParse.botName("""{"ok":true,"result":{"id":1,"is_bot":true,"first_name":"Nagyi","username":"nagyi_bot"}}"""))
        assertEquals(null, TelegramParse.botName("""{"ok":false,"error_code":401,"description":"Unauthorized"}"""))
        assertEquals(null, TelegramParse.botName("nem json"))
    }

    @Test
    fun `getUpdates - ismetles nelkul, a legutobbi elol`() {
        val json = """{"ok":true,"result":[
            {"update_id":1,"message":{"chat":{"id":111,"first_name":"Dani","type":"private"},"text":"szia"}},
            {"update_id":2,"message":{"chat":{"id":-222,"title":"Csalad","type":"group"},"text":"x"}},
            {"update_id":3,"message":{"chat":{"id":111,"first_name":"Dani","username":"dani","type":"private"},"text":"ujra"}}
        ]}"""
        assertEquals(
            listOf(TelegramParse.Chat("111", "Dani (@dani)"), TelegramParse.Chat("-222", "Csalad")),
            TelegramParse.chats(json),
        )
        assertTrue(TelegramParse.chats("""{"ok":false}""").isEmpty())
    }
}

class BatteryWatchTest {

    @Test
    fun `indulaskor nincs riasztas`() {
        val w = BatteryWatch()
        assertTrue(w.update(15, isPlugged = false, low = 20, critical = 10).isEmpty())
    }

    @Test
    fun `kuszob atlepese egyszer szol, ingadozasra nem ismetel`() {
        val w = BatteryWatch()
        w.update(25, false, 20, 10)
        assertEquals(listOf(AlertEvent.BATTERY_LOW), w.update(20, false, 20, 10))
        assertTrue(w.update(21, false, 20, 10).isEmpty())
        assertTrue(w.update(20, false, 20, 10).isEmpty())
        assertEquals(listOf(AlertEvent.BATTERY_CRITICAL), w.update(10, false, 20, 10))
        assertTrue(w.update(9, false, 20, 10).isEmpty())
    }

    @Test
    fun `tolto fel es le, tele akku`() {
        val w = BatteryWatch()
        w.update(50, false, 20, 10)
        assertEquals(listOf(AlertEvent.CHARGER_CONNECTED), w.update(50, true, 20, 10))
        assertEquals(listOf(AlertEvent.BATTERY_FULL), w.update(100, true, 20, 10))
        assertTrue(w.update(100, true, 20, 10).isEmpty())
        assertEquals(listOf(AlertEvent.CHARGER_DISCONNECTED), w.update(100, false, 20, 10))
    }

    @Test
    fun `toltes utan ujra elesedik`() {
        val w = BatteryWatch()
        w.update(25, false, 20, 10)
        w.update(19, false, 20, 10)
        w.update(19, true, 20, 10)
        assertEquals(listOf(AlertEvent.CHARGER_DISCONNECTED, AlertEvent.BATTERY_LOW), w.update(19, false, 20, 10))
    }
}

class BridgeLinkTest {

    @Test
    fun `soha nem volt jel - nincs riasztas`() {
        val l = BridgeLink(missesForLoss = 3)
        repeat(5) { assertNull(l.onPingSent()) }
        assertNull(l.onReply())
    }

    @Test
    fun `elveszett es visszajott`() {
        val l = BridgeLink(missesForLoss = 3)
        l.onPingSent(); assertNull(l.onReply())
        assertNull(l.onPingSent())
        assertNull(l.onPingSent())
        assertEquals(AlertEvent.BRIDGE_LOST, l.onPingSent())
        assertNull(l.onPingSent())
        assertEquals(AlertEvent.BRIDGE_RESTORED, l.onReply())
        assertNull(l.onReply())
    }

    @Test
    fun `egy-egy elveszett valasz meg nem jelvesztes`() {
        val l = BridgeLink(missesForLoss = 3)
        l.onReply()
        repeat(10) {
            assertNull(l.onPingSent())
            assertNull(l.onPingSent())
            assertNull(l.onReply())
        }
    }
}

class MqttPacketsTest {

    private fun hex(b: ByteArray) = b.joinToString(" ") { "%02X".format(it) }

    @Test
    fun `hatralevo hossz - a szabvany peldai`() {
        assertEquals("00", hex(MqttPackets.remainingLength(0)))
        assertEquals("7F", hex(MqttPackets.remainingLength(127)))
        assertEquals("80 01", hex(MqttPackets.remainingLength(128)))
        assertEquals("FF 7F", hex(MqttPackets.remainingLength(16_383)))
        assertEquals("80 80 01", hex(MqttPackets.remainingLength(16_384)))
        assertEquals("FF FF FF 7F", hex(MqttPackets.remainingLength(268_435_455)))
    }

    @Test
    fun `connect felhasznalo nelkul`() {
        assertEquals(
            "10 0E 00 04 4D 51 54 54 04 02 00 1E 00 02 69 64",
            hex(MqttPackets.connect("id", "", "")),
        )
    }

    @Test
    fun `connect felhasznaloval es jelszoval`() {
        val p = MqttPackets.connect("id", "u", "p")
        assertEquals(0xC2, p[9].toInt() and 0xFF) // user + pass + tiszta munkamenet
        assertTrue(hex(p).endsWith("00 01 75 00 01 70"))
    }

    @Test
    fun `publish qos1 retain`() {
        assertEquals(
            "33 08 00 01 74 00 07 68 69 21",
            hex(MqttPackets.publish("t", "hi!".toByteArray(), packetId = 7, retain = true)),
        )
    }

    @Test
    fun `connack es puback felismerese`() {
        assertEquals(0, MqttPackets.connackCode(byteArrayOf(0x20, 2, 0, 0)))
        assertEquals(5, MqttPackets.connackCode(byteArrayOf(0x20, 2, 0, 5)))
        assertNull(MqttPackets.connackCode(byteArrayOf(0x40, 2, 0, 0)))
        assertTrue(MqttPackets.isPubAck(byteArrayOf(0x40, 2, 0, 7), 7))
        assertFalse(MqttPackets.isPubAck(byteArrayOf(0x40, 2, 0, 8), 7))
    }
}
