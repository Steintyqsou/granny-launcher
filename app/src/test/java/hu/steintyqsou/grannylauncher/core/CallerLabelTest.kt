package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallerLabelTest {

    private val ismeretlen = "Ismeretlen szám"
    private val nevjegyek = listOf(
        Contact("Kata", "+36 30 123 4567"),
        Contact("Dr. Nagy István", "06 1 234 5678"),
    )

    @Test
    fun `ismert hivonal a nev van felul, a szam alatta`() {
        val sorok = CallerLabel.of("+36 30 123 4567", nevjegyek, ismeretlen)
        assertEquals("Kata", sorok.title)
        assertEquals("+36 30 123 4567", sorok.subtitle)
    }

    @Test
    fun `mas alakban irt szam is megtalalja a nevet`() {
        // A hivaskor kapott szam ritkan ugyanabban az alakban jon, mint a nevjegy.
        for (alak in listOf("06301234567", "0036301234567", "+3630/123-4567", "30 123 4567")) {
            assertEquals("nem talalta meg: $alak", "Kata", CallerLabel.of(alak, nevjegyek, ismeretlen).title)
        }
    }

    @Test
    fun `ismeretlen hivonal a SZAM all felul, es nincs also sor`() {
        // Ez a lenyeg: vagy nev, vagy szam - de a szam ala megegyszer a szamot
        // kiirni csak zaj, ket "ismeretlen szam" pedig semmit nem mond.
        val sorok = CallerLabel.of("+36 70 999 8877", nevjegyek, ismeretlen)
        assertEquals("+36 70 999 8877", sorok.title)
        assertEquals("", sorok.subtitle)
    }

    @Test
    fun `szam nelkul egyetlen sor marad`() {
        for (ures in listOf("", "   ", "\t")) {
            val sorok = CallerLabel.of(ures, nevjegyek, ismeretlen)
            assertEquals(ismeretlen, sorok.title)
            assertEquals("", sorok.subtitle)
        }
    }

    @Test
    fun `a ket sor sosem azonos`() {
        val esetek = listOf("", "   ", "+36 30 123 4567", "06301234567", "+36 70 999 8877", "112")
        for (szam in esetek) {
            val sorok = CallerLabel.of(szam, nevjegyek, ismeretlen)
            if (sorok.subtitle.isNotEmpty()) {
                assertNotEquals("ugyanaz keteszer: '$szam'", sorok.title, sorok.subtitle)
            }
            assertTrue("ures fejlec: '$szam'", sorok.title.isNotEmpty())
        }
    }

    @Test
    fun `ures nevjegyzek eseten a szam all felul`() {
        val sorok = CallerLabel.of("+36 30 123 4567", emptyList(), ismeretlen)
        assertEquals("+36 30 123 4567", sorok.title)
        assertEquals("", sorok.subtitle)
    }

    @Test
    fun `ures nevu nevjegy nem irja felul a szamot`() {
        // Serult nevjegybol ures fejlec lenne - onnantol a nagyi nem lat semmit.
        val rossz = listOf(Contact("", "+36 30 123 4567"), Contact("   ", "+36 30 123 4567"))
        val sorok = CallerLabel.of("+36 30 123 4567", rossz, ismeretlen)
        assertEquals("+36 30 123 4567", sorok.title)
    }

    @Test
    fun `szam nelkul a halozat neve jobb, mint az ismeretlen`() {
        val sorok = CallerLabel.of("", nevjegyek, ismeretlen, networkName = "Rendelo")
        assertEquals("Rendelo", sorok.title)
        assertEquals("", sorok.subtitle)
    }

    @Test
    fun `a sajat nevjegy eros a halozat nevenel`() {
        // A nagyi azt a nevet ismeri, amit o irt be a nevjegyekbe.
        val sorok = CallerLabel.of("+36 30 123 4567", nevjegyek, ismeretlen, networkName = "KOVACS K")
        assertEquals("Kata", sorok.title)
    }

    @Test
    fun `ismeretlen szamnal a halozat neve all felul, a szam alatta`() {
        val sorok = CallerLabel.of("+36 70 999 8877", nevjegyek, ismeretlen, networkName = "Posta")
        assertEquals("Posta", sorok.title)
        assertEquals("+36 70 999 8877", sorok.subtitle)
    }

    @Test
    fun `ures halozati nev nem irja felul a szamot`() {
        for (ures in listOf("", "   ")) {
            val sorok = CallerLabel.of("+36 70 999 8877", nevjegyek, ismeretlen, networkName = ures)
            assertEquals("+36 70 999 8877", sorok.title)
            assertEquals("", sorok.subtitle)
        }
    }

    @Test
    fun `rovid hivoszam is megjelenik`() {
        assertEquals("112", CallerLabel.of("112", nevjegyek, ismeretlen).title)
    }
}
