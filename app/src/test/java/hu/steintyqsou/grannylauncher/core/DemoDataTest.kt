package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class DemoDataTest {

    private val zone = TimeZone.getTimeZone("Europe/Budapest")
    private val now = 1_791_626_400_000L

    @Test
    fun `mindenbol eleg van, hogy a lista gorgetheto legyen`() {
        for (lang in AppLanguage.values()) {
            val d = DemoData.build(lang, now, zone)
            // Egy kepernyore kb. 5 sor fer: ennel tobb kell mindenbol.
            assertTrue(lang.name, d.favorites.size >= 8)
            assertTrue(lang.name, d.contacts.size >= 25)
            assertTrue(lang.name, d.callLog.size >= 10)
            assertTrue(lang.name, d.inbox.size >= 10)
        }
    }

    @Test
    fun `van nem fogadott hivas es olvasatlan uzenet - a jelvenyek sem uresek`() {
        val d = DemoData.build(AppLanguage.HU, now, zone)
        assertTrue(CallLogGrouping.missedCallerCount(d.callLog) > 0)
        assertEquals(3, d.unreadKeys.size)
        assertTrue(d.unreadKeys.all { key -> d.inbox.any { it.key == key } })
    }

    @Test
    fun `a nyelv szerinti nevek es szovegek`() {
        val hu = DemoData.build(AppLanguage.HU, now, zone)
        val en = DemoData.build(AppLanguage.EN, now, zone)
        assertTrue(hu.contacts.any { it.name == "Kovács Kata" })
        assertTrue(en.contacts.any { it.name == "Emma Smith" })
        assertTrue(en.inbox.none { it.text.contains("Mama") })
    }

    @Test
    fun `a peldaszamok kitalalt tartomanybol valok, es nem ismetlodnek`() {
        val hu = DemoData.build(AppLanguage.HU, now, zone).contacts.map { it.number }
        assertTrue(hu.all { it.startsWith("+36 30 555 ") })
        assertEquals(hu.size, hu.toSet().size)
        assertTrue(DemoData.number(AppLanguage.EN, 0).startsWith("+44 7700 900"))
    }

    @Test
    fun `a peldanevjegyek nem tevesztheto ossze valodival - negativ azonosito`() {
        // A valodi nevjegy azonositoja pozitiv; igy egy veletlen szerkesztes
        // sem irhat at egy valodi nevjegyet.
        assertTrue(DemoData.build(AppLanguage.HU, now, zone).contacts.all { it.id < 0 })
    }
}
