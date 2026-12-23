package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** A kódban előálló szövegek angolul is — a magyar viselkedés változatlan. */
class AppLanguageTextTest {

    private val zone = TimeZone.getTimeZone("Europe/Budapest")

    // 2026-10-10 (szombat) 12:00 helyi ido
    private val now = 1_791_626_400_000L
    private val day = 24 * 3600 * 1000L

    @Test
    fun `ismeretlen nyelvkodra magyar, a regio nem szamit`() {
        assertEquals(AppLanguage.HU, AppLanguage.of("zz"))
        assertEquals(AppLanguage.HU, AppLanguage.of(null))
        assertEquals(AppLanguage.EN, AppLanguage.of("en-US"))
    }

    @Test
    fun `idocimke angolul`() {
        assertEquals("Yesterday", RelativeTime.label(now - day, now, zone, AppLanguage.EN))
        assertEquals("Tegnap", RelativeTime.label(now - day, now, zone, AppLanguage.HU))
        assertEquals("Wednesday", RelativeTime.label(now - 3 * day, now, zone, AppLanguage.EN))
        assertEquals("Sep 30", RelativeTime.label(now - 10 * day, now, zone, AppLanguage.EN))
    }

    @Test
    fun `datum angolul`() {
        assertEquals("Saturday, 10 October 2026", ClockFormat.date(now, zone, AppLanguage.EN))
        assertEquals("2026. október 10., szombat", ClockFormat.date(now, zone, AppLanguage.HU))
    }

    @Test
    fun `hivasnaplo felirat angolul`() {
        val row = CallLogRow("Kata", "1", "12:00", CallDirection.INCOMING, missed = true, count = 3)
        assertEquals("Missed · 3 calls", CallLogGrouping.describe(row, AppLanguage.EN))
        assertEquals("Nem fogadott · 3 hívás", CallLogGrouping.describe(row))
    }

    @Test
    fun `angol nevjegyracs A-Z, ekezetes kezdobetu az alapbetu ala`() {
        assertEquals(26, ContactAlphabet.letters(AppLanguage.EN).size)
        assertEquals(setOf("E", "S"), ContactAlphabet.clustersOf("Élise Smith", AppLanguage.EN))
        assertEquals(setOf("S"), ContactAlphabet.clustersOf("Dr. Smith", AppLanguage.EN))
        // Magyarul a tobbjegyu betu marad.
        assertTrue("CS" in ContactAlphabet.clustersOf("Csizmadia Ilona", AppLanguage.HU))
    }

    @Test
    fun `angol billentyuzeten nincs ekezetes betu`() {
        val keys = Keyboard.keys(Keyboard.Layout.LETTERS, AppLanguage.EN)
        assertEquals(26, keys.size)
        assertTrue(keys.none { it in setOf("Á", "É", "Ő", "Ű") })
    }
}
