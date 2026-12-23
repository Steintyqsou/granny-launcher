package hu.steintyqsou.grannylauncher.core

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardTest {

    private val eredetiLocale: Locale = Locale.getDefault()

    @After
    fun helyreallit() {
        Locale.setDefault(eredetiLocale)
    }

    @Test
    fun `a magyar abece minden betuje rajta van, egyszer`() {
        // A hianyzo betut nehez eszrevenni: az ember addig keresi az O-t, amig
        // fel nem adja. A duplikatum meg ket helyre teszi ugyanazt.
        val vart = "AÁBCDEÉFGHIÍJKLMNOÓÖŐPQRSTUÚÜŰVWXYZ".map { it.toString() }
        assertEquals(vart, Keyboard.LETTERS)
        assertEquals(Keyboard.LETTERS.size, Keyboard.LETTERS.toSet().size)
    }

    @Test
    fun `az ekezetes betuk kulon gombon vannak`() {
        for (betu in listOf("Á", "É", "Í", "Ó", "Ö", "Ő", "Ú", "Ü", "Ű")) {
            assertTrue("hianyzik: $betu", betu in Keyboard.LETTERS)
        }
    }

    @Test
    fun `a rács kiosztasa osztható marad`() {
        // Ha a betuk szama nem osztható az oszlopszammal, az utolso sor csonka
        // lesz - ez nem hiba, de a 35 betu / 5 oszlop pont kijon, es ezt
        // szandekosan tartjuk.
        assertEquals(35, Keyboard.LETTERS.size)
        assertEquals(0, Keyboard.LETTERS.size % Keyboard.columns(Keyboard.Layout.LETTERS))
        assertEquals(0, Keyboard.SIGNS.size % Keyboard.columns(Keyboard.Layout.SIGNS))
        assertEquals(0, Keyboard.PHONE.size % Keyboard.columns(Keyboard.Layout.PHONE))
    }

    @Test
    fun `a mondat elso betuje magatol nagy`() {
        assertEquals("S", Keyboard.type("", "s", caps = false, maxLength = 100))
        assertEquals("Szia", Keyboard.type("Szi", "A", caps = false, maxLength = 100).let {
            // a tobbi betu kicsi marad
            assertEquals("Szia", it); it
        })
    }

    @Test
    fun `a mondat kozepen kisbetu jon a nagybetus gombrol`() {
        // A gombokon NAGYBETU van (ugy olvashato), de a szovegbe kisbetu kerul.
        assertEquals("Sz", Keyboard.type("S", "Z", caps = false, maxLength = 100))
    }

    @Test
    fun `pont utan szokozzel uj mondat kezdodik`() {
        assertTrue(Keyboard.startsSentence("Jol vagyok. "))
        assertTrue(Keyboard.startsSentence("Hol vagy? "))
        assertTrue(Keyboard.startsSentence("Gyere! "))
        assertEquals("Jol vagyok. M", Keyboard.type("Jol vagyok. ", "m", false, 100))
    }

    @Test
    fun `a pont utan KOZVETLENUL nem nagybetu jon`() {
        // Ez a nema hiba: "Ma.Megyek" helyett "Ma.megyek" - a szam es a rovidites
        // is elromlana (pl. "10.Emelet").
        assertFalse(Keyboard.startsSentence("Ma."))
        assertEquals("Ma.m", Keyboard.type("Ma.", "M", false, 100))
    }

    @Test
    fun `a nagybetu kapcsolo mindent nagybetuvel ir`() {
        assertEquals("Szia MOST", Keyboard.type("Szia MOS", "t", caps = true, maxLength = 100))
    }

    @Test
    fun `TOROK nyelvi beallitas mellett is magyar betut ir`() {
        // A legdrágább néma hiba ebben az osztályban. Török Locale-lal az
        // alapertelmezett uppercase az "i"-bol "İ"-t csinal, a lowercase az
        // "I"-bol "ı"-t. A szoveg elmegy, csak epp olvashatatlan.
        Locale.setDefault(Locale.forLanguageTag("tr"))
        assertEquals("I", Keyboard.type("", "i", caps = false, maxLength = 100))
        assertEquals("Ii", Keyboard.type("I", "I", caps = false, maxLength = 100))
        assertEquals("Í", Keyboard.type("", "í", caps = false, maxLength = 100))
    }

    @Test
    fun `a szokoz nem kerulhet a szoveg elejere`() {
        assertEquals("", Keyboard.type("", " ", caps = false, maxLength = 100))
    }

    @Test
    fun `dupla szokoz nem lesz`() {
        assertEquals("Szia ", Keyboard.type("Szia ", " ", caps = false, maxLength = 100))
    }

    @Test
    fun `a hosszkorlaton tul nem ir tovabb`() {
        val tele = "x".repeat(10)
        assertEquals(tele, Keyboard.type(tele, "a", caps = false, maxLength = 10))
    }

    @Test
    fun `az elnyelt szokoz nem szamit bele a hosszba`() {
        // A hosszkorlat-ellenorzes a szokoz-szabaly UTAN van: kulonben a tele
        // szoveg vegen a szokoz meg hozzafuzodne.
        val tele = "x".repeat(9) + " "
        assertEquals(tele, Keyboard.type(tele, " ", caps = false, maxLength = 10))
    }

    @Test
    fun `a torles egy karaktert vesz le`() {
        assertEquals("Szi", Keyboard.backspace("Szia"))
        assertEquals("", Keyboard.backspace("a"))
        // Ures szovegen sem szall el.
        assertEquals("", Keyboard.backspace(""))
    }

    @Test
    fun `a betu-szam valto oda-vissza ugyanoda ter`() {
        assertEquals(Keyboard.Layout.SIGNS, Keyboard.toggled(Keyboard.Layout.LETTERS))
        assertEquals(
            Keyboard.Layout.LETTERS,
            Keyboard.toggled(Keyboard.toggled(Keyboard.Layout.LETTERS)),
        )
    }

    @Test
    fun `telefonszamnal nincs betu-valtas`() {
        // Szamhoz betut kinalni csak zavar: nem lehet betut tarcsazni.
        assertFalse(Keyboard.canSwitchLayout(Keyboard.Layout.PHONE))
        assertEquals(Keyboard.Layout.PHONE, Keyboard.toggled(Keyboard.Layout.PHONE))
        assertTrue(Keyboard.canSwitchLayout(Keyboard.Layout.LETTERS))
    }

    @Test
    fun `a telefon-kiosztason csak tarcsazhato jel van`() {
        for (key in Keyboard.PHONE) {
            assertTrue("nem tarcsazhato: $key", key.first().isDigit() || key in listOf("+", "#", "*"))
        }
    }

    @Test
    fun `a betumeret csokken, de sosem nulla`() {
        var elozo = Int.MAX_VALUE
        for (hossz in listOf(0, 40, 41, 90, 91, 160, 161, 480)) {
            val meret = Keyboard.displayTextSizeSp(hossz)
            assertTrue("$hossz karakternel $meret sp", meret in 18..40)
            assertTrue("nott a betumeret $hossz karakternel", meret <= elozo)
            elozo = meret
        }
    }
}
