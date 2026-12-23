package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageInboxTest {

    private fun uzenet(kitol: String, ido: Long) =
        Message(from = kitol, address = "+3630$kitol", timeLabel = "10:00", text = "szoveg", timestamp = ido)

    private val a = uzenet("1", 100)
    private val b = uzenet("2", 200)
    private val c = uzenet("3", 300)
    private val mind = listOf(a, b, c)

    @Test
    fun `az olvasatlan az, ami a rendszer szerint is olvasatlan`() {
        val eredmeny = MessageInbox.unread(mind, setOf(a.key, b.key), emptySet())
        assertEquals(listOf(a, b), eredmeny)
    }

    @Test
    fun `elolvasas utan eltunik a listabol`() {
        // Ez a lenyeg: amit megnyitottunk, az nem jon vissza olvasatlankent.
        val elotte = MessageInbox.unread(mind, setOf(a.key, b.key), emptySet())
        val utana = MessageInbox.unread(mind, setOf(a.key, b.key), setOf(a.key))
        assertEquals(2, elotte.size)
        assertEquals(listOf(b), utana)
    }

    @Test
    fun `ha mindet elolvastuk, ures a lista - nem esik vissza az osszesre`() {
        // Korabban ures olvasatlan-listanal a legutobbi tiz uzenetet mutattam.
        // Az hihetoen nezett ki, es pont azt mosta el, hogy van-e uj uzenet.
        assertTrue(MessageInbox.unread(mind, setOf(a.key, b.key, c.key), mind.map { it.key }.toSet()).isEmpty())
        assertTrue(MessageInbox.unread(mind, emptySet(), emptySet()).isEmpty())
    }

    @Test
    fun `a mas appban elolvasott uzenet nem jelenik meg ujkent`() {
        // A rendszer szerint mar olvasott: hiaba nincs a sajat listankban.
        assertTrue(MessageInbox.unread(mind, emptySet(), setOf(a.key)).isEmpty())
    }

    @Test
    fun `a szamlalo ugyanazt adja, mint a lista`() {
        for (rendszer in listOf(emptySet(), setOf(a.key), setOf(a.key, b.key), mind.map { it.key }.toSet())) {
            for (sajat in listOf(emptySet(), setOf(a.key), setOf(a.key, c.key))) {
                assertEquals(
                    MessageInbox.unread(mind, rendszer, sajat).size,
                    MessageInbox.unreadCount(mind, rendszer, sajat),
                )
            }
        }
    }

    @Test
    fun `az egyedi vizsgalat egyezik a listaval`() {
        val rendszer = setOf(a.key, b.key)
        val sajat = setOf(a.key)
        val lista = MessageInbox.unread(mind, rendszer, sajat)
        for (m in mind) {
            assertEquals(m in lista, MessageInbox.isUnread(m, rendszer, sajat))
        }
        assertFalse(MessageInbox.isUnread(a, rendszer, sajat))
        assertTrue(MessageInbox.isUnread(b, rendszer, sajat))
    }

    @Test
    fun `ures bemenetre sem omlik ossze`() {
        assertTrue(MessageInbox.unread(emptyList(), setOf("x"), setOf("y")).isEmpty())
        assertEquals(0, MessageInbox.unreadCount(emptyList(), emptySet(), emptySet()))
    }
}
