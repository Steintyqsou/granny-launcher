package hu.steintyqsou.grannylauncher.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

class HungarianAlphabetTest {

    private lateinit var eredetiLocale: Locale

    @Before fun ment() { eredetiLocale = Locale.getDefault() }
    @After fun vissza() { Locale.setDefault(eredetiLocale) }

    @Test
    fun `a hosszabb tobbjegyu betu nyer`() {
        // Ha a "DZ"-t nezzuk eloszor, a "Dzsingisz" a DZ ala kerul, a DZS pedig
        // orokre ures marad - hiba nelkul, csak epp sosem talalhato meg.
        assertEquals("DZS", HungarianAlphabet.startCluster("Dzsingisz"))
        assertEquals("DZ", HungarianAlphabet.startCluster("Dzatlan"))
        assertEquals("D", HungarianAlphabet.startCluster("Dobos"))
        assertEquals("CS", HungarianAlphabet.startCluster("Csizmadia"))
        assertEquals("C", HungarianAlphabet.startCluster("Cinege"))
        assertEquals("SZ", HungarianAlphabet.startCluster("Szabó"))
        assertEquals("S", HungarianAlphabet.startCluster("Sándor"))
        assertEquals("ZS", HungarianAlphabet.startCluster("Zsigmond"))
        assertEquals("Z", HungarianAlphabet.startCluster("Zoltán"))
        assertEquals("NY", HungarianAlphabet.startCluster("Nyíri"))
        assertEquals("N", HungarianAlphabet.startCluster("Nagy"))
        assertEquals("GY", HungarianAlphabet.startCluster("Gyürki"))
        assertEquals("G", HungarianAlphabet.startCluster("Gál"))
        assertEquals("TY", HungarianAlphabet.startCluster("Tyukodi"))
        assertEquals("T", HungarianAlphabet.startCluster("Takács"))
        assertEquals("LY", HungarianAlphabet.startCluster("Lyukas"))
        assertEquals("L", HungarianAlphabet.startCluster("Lakatos"))
    }

    @Test
    fun `az ekezetes betu sajat rekesz`() {
        assertEquals("Á", HungarianAlphabet.startCluster("Ábel"))
        assertEquals("A", HungarianAlphabet.startCluster("Antal"))
        assertEquals("Ő", HungarianAlphabet.startCluster("Őrsi"))
        assertEquals("Ö", HungarianAlphabet.startCluster("Ödön"))
        assertEquals("Ú", HungarianAlphabet.startCluster("Úri"))
        assertEquals("Ü", HungarianAlphabet.startCluster("Üveges"))
    }

    @Test
    fun `torok locale alatt sem torik el az I`() {
        // A parameter nelkuli uppercase()/lowercase() torok locale-ban az i/I
        // parost elrontja, es a teljes I-rekesz uresen maradna.
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
        assertEquals("I", HungarianAlphabet.startCluster("Illés"))
        assertEquals("I", HungarianAlphabet.startCluster("illés"))
        assertEquals("Í", HungarianAlphabet.startCluster("Íjgyártó"))
    }

    @Test
    fun `ures nevbol ures rekesz lesz, nem osszeomlas`() {
        assertEquals("", HungarianAlphabet.startCluster(""))
        assertTrue(HungarianAlphabet.clustersOf("").isEmpty())
        assertTrue(HungarianAlphabet.clustersOf("   ").isEmpty())
    }

    @Test
    fun `a nev minden szava indexelve van`() {
        assertEquals(setOf("K"), HungarianAlphabet.clustersOf("Kovács Kata"))
        assertEquals(setOf("H", "P"), HungarianAlphabet.clustersOf("Halász Péter"))
        assertEquals(setOf("CS", "I"), HungarianAlphabet.clustersOf("Csizmadia Ilona"))
    }

    @Test
    fun `a Dr cim nem szamit betunek`() {
        // "Dr. Nagy István" a N (es I) alatt keresendo, nem a D alatt - kulonben
        // az osszes orvos egy rekeszbe csuszik, es senki nem talalja oket.
        val rekeszek = HungarianAlphabet.clustersOf("Dr. Nagy István")
        assertEquals(setOf("N", "I"), rekeszek)
        assertFalse("a D nem lehet benne", "D" in rekeszek)
    }

    @Test
    fun `az abece 44 betut tartalmaz, ismetles nelkul`() {
        assertEquals(44, HungarianAlphabet.LETTERS.size)
        assertEquals(HungarianAlphabet.LETTERS.size, HungarianAlphabet.LETTERS.toSet().size)
        assertEquals("A", HungarianAlphabet.LETTERS.first())
        assertEquals("ZS", HungarianAlphabet.LETTERS.last())
    }

    @Test
    fun `minden tobbjegyu betu szerepel az abeceben`() {
        for (d in listOf("CS", "DZ", "DZS", "GY", "LY", "NY", "SZ", "TY", "ZS")) {
            assertTrue("hianyzik az abecebol: $d", d in HungarianAlphabet.LETTERS)
        }
    }

    @Test
    fun `a szures a helyes neveket adja`() {
        val nevek = listOf(
            "Alma Sámuel", "Csizmadia Ilona", "Dobos Márta", "Dr. Nagy István",
            "Szabó Anna", "Sándor Béla", "Zsigmond Klára", "Zoltai Ede",
        )
        assertEquals(listOf("Csizmadia Ilona"), HungarianAlphabet.matches(nevek, "CS"))
        assertEquals(listOf("Szabó Anna"), HungarianAlphabet.matches(nevek, "SZ"))
        // Az "Alma Sámuel" is ide tartozik: a nev MINDEN szava indexelve van,
        // vagyis a keresztnevre is meg lehet talalni. Az eredeti elvarasom volt rossz.
        assertEquals(listOf("Alma Sámuel", "Sándor Béla"), HungarianAlphabet.matches(nevek, "S"))
        assertEquals(listOf("Zsigmond Klára"), HungarianAlphabet.matches(nevek, "ZS"))
        assertEquals(listOf("Zoltai Ede"), HungarianAlphabet.matches(nevek, "Z"))
        assertEquals(listOf("Dr. Nagy István"), HungarianAlphabet.matches(nevek, "N"))
        assertTrue(HungarianAlphabet.matches(nevek, "Q").isEmpty())
    }
}
