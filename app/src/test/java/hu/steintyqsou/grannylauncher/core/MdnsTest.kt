package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MdnsTest {

    /** Egy valasz, ahogy a hid kuldene: kerdes visszhangja + A-rekord, tomoritett nevvel. */
    private fun response(name: String, ip: IntArray, withQuestion: Boolean = true): ByteArray {
        val q = Mdns.buildQuery(name)
        val out = java.io.ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v ushr 8 and 0xFF); out.write(v and 0xFF) }
        u16(0); u16(0x8400)                 // valasz, hiteles
        u16(if (withQuestion) 1 else 0); u16(1); u16(0); u16(0)
        val nameBytes = q.copyOfRange(12, q.size - 4)
        if (withQuestion) {
            out.write(nameBytes); u16(1); u16(1)
            out.write(0xC0); out.write(12)  // mutato a kerdes nevere
        } else {
            out.write(nameBytes)
        }
        u16(1); u16(0x8001)                 // A, IN + cache-flush
        u16(0); u16(120)                    // TTL
        u16(4); ip.forEach { out.write(it) }
        return out.toByteArray()
    }

    @Test
    fun `a kerdes szabalyos A-rekord kerdes QU bittel`() {
        val q = Mdns.buildQuery("rfconnect.local")
        assertEquals(1, q[5].toInt())                       // 1 kerdes
        val name = byteArrayOf(9) + "rfconnect".toByteArray() + byteArrayOf(5) +
            "local".toByteArray() + byteArrayOf(0)
        assertArrayEquals(name, q.copyOfRange(12, 12 + name.size))
        // tipus A, osztaly IN + QU: kulonben a valasz szort lenne, es alvo
        // telefonnal eldobodna
        assertArrayEquals(byteArrayOf(0, 1, 0x80.toByte(), 1), q.copyOfRange(q.size - 4, q.size))
    }

    @Test
    fun `a tomoritett nevu valaszbol kiolvassa a cimet`() {
        val r = response("rfconnect.local", intArrayOf(192, 168, 4, 1))
        assertEquals("192.168.4.1", Mdns.parseA(r, r.size, "rfconnect.local"))
    }

    @Test
    fun `a nev kis-nagybetuje es a zaro pont nem szamit`() {
        val r = response("RFConnect.local", intArrayOf(10, 0, 0, 200), withQuestion = false)
        assertEquals("10.0.0.200", Mdns.parseA(r, r.size, "rfconnect.local."))
    }

    @Test
    fun `masik eszkoz valasza nem keveredik bele`() {
        // Ugyanazon a halozaton mas is valaszolhat mDNS-re: annak a cime nem
        // lehet a hid cime.
        val r = response("printer.local", intArrayOf(192, 168, 1, 9))
        assertNull(Mdns.parseA(r, r.size, "rfconnect.local"))
    }

    @Test
    fun `serult vagy csonka csomagra nem dob`() {
        val r = response("rfconnect.local", intArrayOf(192, 168, 4, 1))
        assertNull(Mdns.parseA(r, r.size - 3, "rfconnect.local"))
        assertNull(Mdns.parseA(ByteArray(5), 5, "rfconnect.local"))
        // hurkolt mutato
        val loop = byteArrayOf(0, 0, 0x84.toByte(), 0, 0, 0, 0, 1, 0, 0, 0, 0, 0xC0.toByte(), 12)
        assertNull(Mdns.parseA(loop, loop.size, "rfconnect.local"))
    }

    @Test
    fun `csak a local nev megy mDNS-re`() {
        assertTrue(Mdns.isMdnsName("rfconnect.local"))
        assertTrue(Mdns.isMdnsName(" RFConnect.LOCAL. "))
        assertFalse(Mdns.isMdnsName("192.168.4.1"))
        assertFalse(Mdns.isMdnsName("example.com"))
    }
}
