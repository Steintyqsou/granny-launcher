package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HyphenationTest {

    private fun jelNelkul(s: String) = s.replace(Hyphenation.SOFT_HYPHEN.toString(), "")

    @Test
    fun `a tobbjegyu betu nem szakad kette`() {
        assertEquals(listOf("Sz", "a", "b", "ó"), Hyphenation.splitToUnits("Szabó"))
        assertEquals(listOf("Dzs", "u", "n", "g", "e", "l"), Hyphenation.splitToUnits("Dzsungel"))
        assertEquals(listOf("e", "gy"), Hyphenation.splitToUnits("egy"))
    }

    @Test
    fun `a bontas nem veszit es nem told betut`() {
        // A leghosszabb-egyezes konnyen csuszik el egyet: ez a teszt a hosszon fogja meg.
        for (szo in listOf("Szabó", "Dzsungel", "Csizmadia", "Árvíztűrő", "gy", "a", "")) {
            assertEquals("elveszett vagy tobb lett: '$szo'", szo, Hyphenation.splitToUnits(szo).joinToString(""))
        }
    }

    @Test
    fun `az elvalasztojel eltavolitasa visszaadja az eredeti szot`() {
        for (szo in listOf(
            "Csizmadia", "Árvíztűrő", "tükörfúrógép", "Zsigmond", "Gyürki",
            "alma", "kert", "Szabó", "e", "",
        )) {
            assertEquals("nem hozza vissza: '$szo'", szo, jelNelkul(Hyphenation.hyphenate(szo)))
        }
    }

    @Test
    fun `egy massalhangzonal a hatar a massalhangzo ele kerul`() {
        // "mama": a ket maganhangzo kozott EGY massalhangzo van -> ma-ma.
        // Eloszor az "alma"-t irtam ide, de abban KET massalhangzo van (l, m),
        // vagyis nem ezt az agat merte. Az elvarasom volt hibas, nem a kod.
        assertEquals("ma${Hyphenation.SOFT_HYPHEN}ma", Hyphenation.hyphenate("mama"))
        assertEquals("ke${Hyphenation.SOFT_HYPHEN}rek", Hyphenation.hyphenate("kerek"))
    }

    @Test
    fun `ket massalhangzonal az elso utan kerul`() {
        assertEquals("al${Hyphenation.SOFT_HYPHEN}ma", Hyphenation.hyphenate("alma"))
        assertEquals("er${Hyphenation.SOFT_HYPHEN}re", Hyphenation.hyphenate("erre"))
    }

    @Test
    fun `harom massalhangzonal a design szabalya nem a helyes magyar hatart adja`() {
        // A design szabalya: egy massalhangzonal ele, TOBBNEL az elso utan.
        // Haromnal ez "ker-tre"-t ad, holott helyesen "kert-re" lenne. Meromuvelet,
        // nem javitas: a lagy elvalasztojel csak akkor latszik, ha tenyleg tordelni
        // kell, es a design szabalyat kovetjuk. Ha ez zavaro lesz, ITT kell javitani.
        assertEquals("ker${Hyphenation.SOFT_HYPHEN}tre", Hyphenation.hyphenate("kertre"))
    }

    @Test
    fun `a szo vegen nincs lelogo elvalasztojel`() {
        // Egy szo vegere tett lagy elvalasztojel nem latszik, de a merest elrontja,
        // es soronkent egy pixellel mast ad - eppen eleget ahhoz, hogy kilogjon.
        for (szo in listOf("alma", "kert", "Szabó", "ház", "kutya")) {
            assertFalse(
                "a vegen elvalasztojel maradt: '${Hyphenation.hyphenate(szo)}'",
                Hyphenation.hyphenate(szo).endsWith(Hyphenation.SOFT_HYPHEN),
            )
        }
    }

    @Test
    fun `rovid szoba nem kerul elvalasztojel`() {
        for (szo in listOf("", "a", "az", "egy", "ház")) {
            assertFalse(
                "rovid szoba kerult jel: '$szo'",
                Hyphenation.hyphenate(szo).contains(Hyphenation.SOFT_HYPHEN),
            )
        }
    }

    @Test
    fun `hosszu szo tobb helyen tordelheto`() {
        val eredmeny = Hyphenation.hyphenate("Csizmadia")
        assertTrue("nem tordelte: $eredmeny", eredmeny.count { it == Hyphenation.SOFT_HYPHEN } >= 2)
        assertEquals("Csizmadia", jelNelkul(eredmeny))
    }
}
