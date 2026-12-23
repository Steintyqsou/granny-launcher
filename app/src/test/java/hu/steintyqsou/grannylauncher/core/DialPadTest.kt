package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DialPadTest {

    @Test
    fun `a szamjegy a vegere kerul`() {
        assertEquals("0", DialPad.press("", "0"))
        assertEquals("063", DialPad.press("06", "3"))
        assertEquals("06*", DialPad.press("06", "*"))
    }

    @Test
    fun `a hosszkorlaton tul nem no tovabb`() {
        // Ez a nema hiba: a 15. szamjegy elvesz, a kijelzon 14 marad, es a
        // felhasznalo azt hiszi, jol irta be.
        val tele = "1".repeat(DialPad.MAX_DIGITS)
        assertEquals(DialPad.MAX_DIGITS, tele.length)
        assertEquals(tele, DialPad.press(tele, "9"))
        assertEquals(DialPad.MAX_DIGITS, DialPad.press(tele, "9").length)
    }

    @Test
    fun `a hataron meg elfer az utolso szamjegy`() {
        val majdnem = "1".repeat(DialPad.MAX_DIGITS - 1)
        assertEquals(DialPad.MAX_DIGITS, DialPad.press(majdnem, "9").length)
        assertTrue(DialPad.press(majdnem, "9").endsWith("9"))
    }

    @Test
    fun `a torles ures bemeneten nem omlik ossze`() {
        assertEquals("", DialPad.backspace(""))
        assertEquals("", DialPad.backspace("1"))
        assertEquals("06", DialPad.backspace("063"))
    }

    @Test
    fun `a tizenket gomb a helyes sorrendben van`() {
        assertEquals(12, DialPad.KEYS.size)
        assertEquals(listOf("1", "2", "3"), DialPad.KEYS.take(3))
        assertEquals(listOf("*", "0", "#"), DialPad.KEYS.takeLast(3))
    }

    @Test
    fun `a betuk a telefonos kiosztast koveti`() {
        assertEquals("ABC", DialPad.lettersFor("2"))
        assertEquals("PQRS", DialPad.lettersFor("7"))
        assertEquals("WXYZ", DialPad.lettersFor("9"))
        assertEquals("", DialPad.lettersFor("1"))
        assertEquals("", DialPad.lettersFor("0"))
        assertEquals("", DialPad.lettersFor("*"))
    }

    @Test
    fun `a betumeret a hatarokon pontosan valt`() {
        // A hatar KET oldalat merjuk: csak a "9 alatt" es a "13 felett" mereset
        // veve az egyet csuszo osszehasonlitas eszrevetlen maradna.
        assertEquals(46, DialPad.displayTextSizeSp(0))
        assertEquals(46, DialPad.displayTextSizeSp(9))
        assertEquals(38, DialPad.displayTextSizeSp(10))
        assertEquals(38, DialPad.displayTextSizeSp(12))
        assertEquals(32, DialPad.displayTextSizeSp(13))
        assertEquals(32, DialPad.displayTextSizeSp(15))
        assertEquals(26, DialPad.displayTextSizeSp(16))
    }

    @Test
    fun `a betumeret sosem no a hosszal`() {
        var elozo = Int.MAX_VALUE
        for (h in 0..40) {
            val meret = DialPad.displayTextSizeSp(h)
            assertTrue("h=$h eseten nott a meret", meret <= elozo)
            assertTrue("h=$h eseten nem pozitiv a meret", meret > 0)
            elozo = meret
        }
    }
}
