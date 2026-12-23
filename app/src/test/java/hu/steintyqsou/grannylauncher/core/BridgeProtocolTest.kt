package hu.steintyqsou.grannylauncher.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeProtocolTest {

    @Test
    fun `nyugta`() {
        assertEquals(12L, JSONObject(BridgeProtocol.ack(12)).getLong("seq"))
    }

    @Test
    fun `beallito oldal cime`() {
        assertEquals("http://192.168.4.1/", BridgeProtocol.webUrl("", english = false))
        assertEquals("http://nagyi.local/?lang=en", BridgeProtocol.webUrl(" nagyi.local ", english = true))
        assertEquals("http://[fe80::1]/", BridgeProtocol.webUrl("fe80::1", english = false))
    }

    @Test
    fun `ujrakuldott sorszam csak egyszer szamit`() {
        val r = RecentSeqs(windowMs = 10_000)
        assertTrue(r.firstTime("1.2.3.4", 5, 0))
        assertFalse(r.firstTime("1.2.3.4", 5, 300))
        assertTrue(r.firstTime("5.6.7.8", 5, 300))
        // Az ablak utan (pl. ujraindult hid) ugyanaz a sorszam ujra ervenyes.
        assertTrue(r.firstTime("1.2.3.4", 5, 20_000))
    }
}

class BridgePacketTest {

    @Test
    fun `v2 pong allapottal`() {
        val msg = RadioPacketParser.parse(
            """{"type":"pong","fw":2,"uptime":5000,"rx":3,"defaults":1,"mode":"sta","ssid":"Otthon","rssi":-61,"name":"nagyi","host":"nagyi","apssid":"Nagyi-hid","port":5005,"msg":"default settings!"}""",
            0, "192.168.1.50",
        ) as RadioMessage.Pong
        val st = msg.status
        assertNotNull(st)
        assertTrue(st!!.defaults)
        assertTrue(st.onHomeNetwork)
        assertEquals("nagyi.local", st.mdnsName)
        assertEquals(-61, st.rssi)
        assertEquals("Nagyi-hid", st.apSsid)
    }

    @Test
    fun `v1 pong allapot nelkul`() {
        val msg = RadioPacketParser.parse("""{"type":"pong","uptime":1,"clients":1,"rx":0,"port":5005}""", 0, "x") as RadioMessage.Pong
        assertNull(msg.status)
    }

    @Test
    fun `hb gyari jelzessel, rf sorszammal`() {
        val hb = RadioPacketParser.parse("""{"type":"hb","seq":1,"uptime":10,"rx":0,"defaults":1}""", 0, "x") as RadioMessage.Heartbeat
        assertTrue(hb.defaults)
        val rf = RadioPacketParser.parse("""{"type":"rf","seq":42,"code":1234567,"bits":24,"protocol":1}""", 0, "x") as RadioMessage.Code
        assertEquals(42L, rf.packet.seq)
    }
}
