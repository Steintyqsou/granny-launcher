package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationsTest {

    private fun be(cim: String, szoveg: String, ido: Long, nev: String = "") = Message(
        from = nev.ifEmpty { cim }, address = cim, timeLabel = "", text = szoveg,
        timestamp = ido, direction = MessageDirection.INCOMING,
    )

    private fun ki(cim: String, szoveg: String, ido: Long) = Message(
        from = cim, address = cim, timeLabel = "", text = szoveg,
        timestamp = ido, direction = MessageDirection.OUTGOING,
    )

    @Test
    fun `ugyanaz a szam ketfele leirva EGY csevegés`() {
        // Ez a nema hiba: nyers cim szerint csoportositva ket kulon beszelgetes
        // lenne ugyanazzal az emberrel, es a nagyi nem tudna, melyikbe irjon.
        val uzenetek = listOf(
            be("+36 30 123 4567", "szia", 100, nev = "Kata"),
            ki("06301234567", "szia én is", 200),
        )
        val csevegesek = Conversations.build(uzenetek)
        assertEquals(1, csevegesek.size)
        assertEquals(2, csevegesek[0].messageCount)
    }

    @Test
    fun `a bejovo uzenet neve nyer a puszta szam felett`() {
        val uzenetek = listOf(
            ki("+36 30 123 4567", "elkuldve", 100),
            be("+36 30 123 4567", "valasz", 200, nev = "Kata"),
        )
        assertEquals("Kata", Conversations.build(uzenetek)[0].title)
    }

    @Test
    fun `nev nelkul a szam a cim`() {
        val csevegesek = Conversations.build(listOf(be("+36 70 999 8877", "hello", 100)))
        assertEquals("+36 70 999 8877", csevegesek[0].title)
    }

    @Test
    fun `a legujabb uzenet szerint rendez, nem a cimke szerint`() {
        // Idobelyeg szerint kell rendezni: szovegkent a "júl. 21." a "17:05"
        // moge kerulne, es a tegnapi beszelgetes ulne a lista tetejen.
        val uzenetek = listOf(
            be("+36 30 111 1111", "regi", 1_000),
            be("+36 30 222 2222", "uj", 9_000),
            be("+36 30 333 3333", "kozepes", 5_000),
        )
        val sorrend = Conversations.build(uzenetek).map { it.lastMessage.text }
        assertEquals(listOf("uj", "kozepes", "regi"), sorrend)
    }

    @Test
    fun `a csevegésben a legujabb uzenet latszik elonezetkent`() {
        val uzenetek = listOf(
            be("+36 30 111 1111", "elso", 100),
            ki("+36 30 111 1111", "utolso", 500),
        )
        val cseveges = Conversations.build(uzenetek)[0]
        assertEquals("utolso", cseveges.lastMessage.text)
        assertTrue(cseveges.lastMessage.outgoing)
    }

    @Test
    fun `az olvasatlanokat megszamolja`() {
        val a = be("+36 30 111 1111", "egy", 100)
        val b = be("+36 30 111 1111", "ketto", 200)
        val csevegesek = Conversations.build(listOf(a, b)) { it === a }
        assertEquals(1, csevegesek[0].unreadCount)
        assertTrue(csevegesek[0].hasUnread)

        assertFalse(Conversations.build(listOf(a, b))[0].hasUnread)
    }

    @Test
    fun `cim nelkuli uzenet nem csinal csevegést`() {
        // Ures cimmel egy "nevtelen" beszelgetes jonne letre, amibe nem lehet irni.
        val csevegesek = Conversations.build(listOf(be("", "szemet", 100), be("   ", "ez sem", 200)))
        assertTrue(csevegesek.isEmpty())
    }

    @Test
    fun `a csevegés uzenetei idorendben jonnek`() {
        val uzenetek = listOf(
            ki("+36 30 111 1111", "harmadik", 300),
            be("+36 30 111 1111", "elso", 100),
            be("06301111111", "masodik", 200),
            be("+36 30 999 9999", "mas beszelgetes", 150),
        )
        val kulcs = PhoneNumbers.matchKey("+36 30 111 1111")
        val sorok = Conversations.messagesOf(uzenetek, kulcs)
        assertEquals(listOf("elso", "masodik", "harmadik"), sorok.map { it.text })
    }

    @Test
    fun `ures bemenet ures eredmeny`() {
        assertTrue(Conversations.build(emptyList()).isEmpty())
        assertTrue(Conversations.messagesOf(emptyList(), "301234567").isEmpty())
    }
}
