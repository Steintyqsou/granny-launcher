package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class MmsPduTest {

    private val kep = ByteArray(5000) { (it * 7).toByte() }

    @Test
    fun `a kuldott csomag visszaolvasva ugyanaz - kep es ekezetes szoveg`() {
        val pdu = MmsPdu.encodeSendReq("T123", "+36 30 123 4567", kep, text = "Szia, mama! Őszi kép")
        val back = MmsPdu.decode(pdu)
        assertNotNull(back)
        back!!
        assertEquals(MmsPdu.TYPE_SEND_REQ, back.messageType)
        assertEquals("T123", back.transactionId)
        assertEquals(listOf("+36301234567"), back.to)
        assertEquals(MmsPdu.MULTIPART_MIXED, back.contentType)
        assertEquals(1, back.images.size)
        assertArrayEquals(kep, back.images.single().data)
        assertEquals("image/jpeg", back.images.single().contentType)
        // Az ekezet a nema hiba: rossz karakterkeszlettel kerdojel lenne belole.
        assertEquals("Szia, mama! Őszi kép", back.text)
    }

    @Test
    fun `szoveg nelkul csak a kep megy`() {
        val back = MmsPdu.decode(MmsPdu.encodeSendReq("T1", "06301234567", kep))!!
        assertEquals(1, back.parts.size)
        assertEquals("", back.text)
    }

    @Test
    fun `a cimzett szabvanyos alakban megy, szokozok nelkul`() {
        assertEquals("+36301234567/TYPE=PLMN", MmsPdu.toAddress("+36 30 123-4567"))
    }

    @Test
    fun `az ertesitesbol kiderul, honnan kell letolteni`() {
        // m-notification-ind, ahogy a szolgaltato kuldi
        val out = ByteArrayOutputStream()
        out.write(0x8C); out.write(0x82)
        out.write(0x98); out.write("abc42".toByteArray()); out.write(0)
        out.write(0x8D); out.write(0x92)
        val from = "+36201112222/TYPE=PLMN".toByteArray()
        out.write(0x89); out.write(from.size + 2); out.write(0x80); out.write(from); out.write(0)
        out.write(0x8A); out.write(0x80)
        out.write(0x8E); out.write(2); out.write(0x30); out.write(0x39)   // uzenetmeret
        out.write(0x88); out.write(5); out.write(0x81); out.write(3); out.write(0x01); out.write(0x51); out.write(0x80)
        out.write(0x83); out.write("http://mms.example/get?id=9".toByteArray()); out.write(0)

        val pdu = MmsPdu.decode(out.toByteArray())!!
        assertEquals(MmsPdu.TYPE_NOTIFICATION_IND, pdu.messageType)
        assertEquals("abc42", pdu.transactionId)
        assertEquals("+36201112222", pdu.from)
        assertEquals("http://mms.example/get?id=9", pdu.contentLocation)
    }

    @Test
    fun `a letoltott uzenet reszei, a SMIL-lel es latin-2 nelkuli szoveggel`() {
        val out = ByteArrayOutputStream()
        out.write(0x8C); out.write(0x84)
        out.write(0x98); out.write("x1".toByteArray()); out.write(0)
        out.write(0x8D); out.write(0x92)
        val from = "+36201112222/TYPE=PLMN".toByteArray()
        out.write(0x89); out.write(from.size + 2); out.write(0x80); out.write(from); out.write(0)
        out.write(0x85); out.write(4); out.write(0x66); out.write(0x00); out.write(0x00); out.write(0x01)
        // Content-Type: multipart.related, start parameterrel (amit at kell ugrani)
        val ct = ByteArrayOutputStream()
        ct.write(0xB3); ct.write(0x8A); ct.write("<smil>".toByteArray()); ct.write(0)
        out.write(0x84); out.write(ct.size()); out.write(ct.toByteArray())

        out.write(3)
        fun part(type: ByteArray, data: ByteArray) {
            MmsPdu.writeUintvar(out, type.size)
            MmsPdu.writeUintvar(out, data.size)
            out.write(type); out.write(data)
        }
        part("application/smil".toByteArray() + byteArrayOf(0), "<smil/>".toByteArray())
        part(byteArrayOf(0x9E.toByte()), kep)
        // text/plain, charset=utf-8 ertek-hosszal
        part(byteArrayOf(3, 0x83.toByte(), 0x81.toByte(), 0xEA.toByte()), "Jó éjt!".toByteArray(Charsets.UTF_8))

        val pdu = MmsPdu.decode(out.toByteArray())!!
        assertEquals(MmsPdu.TYPE_RETRIEVE_CONF, pdu.messageType)
        assertEquals("+36201112222", pdu.from)
        assertEquals(0x66000001L, pdu.dateSeconds)
        assertEquals(3, pdu.parts.size)
        assertArrayEquals(kep, pdu.images.single().data)
        assertEquals("Jó éjt!", pdu.text)
    }

    @Test
    fun `a visszaigazolas a tranzakcio azonositojat viszi`() {
        val back = MmsPdu.decode(MmsPdu.encodeNotifyResp("abc42"))!!
        assertEquals(MmsPdu.TYPE_NOTIFYRESP_IND, back.messageType)
        assertEquals("abc42", back.transactionId)
    }

    @Test
    fun `hosszu reszhossz tobb bajtos uintvar - nagy kep is atmegy`() {
        val nagy = ByteArray(300_000) { it.toByte() }
        val back = MmsPdu.decode(MmsPdu.encodeSendReq("T", "1", nagy))!!
        assertArrayEquals(nagy, back.images.single().data)
    }

    @Test
    fun `szemet vagy csonka csomagra null, nem kivetel`() {
        assertNull(MmsPdu.decode(ByteArray(0)))
        assertNull(MmsPdu.decode(byteArrayOf(0x8C.toByte())))
        val jo = MmsPdu.encodeSendReq("T", "1", kep)
        assertNull(MmsPdu.decode(jo.copyOf(jo.size - 100)))
    }

    @Test
    fun `a karakterkeszlet kodjai`() {
        assertEquals(Charsets.UTF_8, MmsPdu.charsetOf(106))
        assertEquals(Charsets.ISO_8859_1, MmsPdu.charsetOf(4))
        assertTrue(MmsPdu.cleanAddress("+3630/TYPE=PLMN") == "+3630")
    }
}
