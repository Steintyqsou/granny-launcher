package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {

    @Test
    fun `ugyanaz a szam tobbfele leirva egyezik`() {
        val alakok = listOf(
            "+36 30 123 4567", "06301234567", "0036301234567",
            "+3630/123-4567", "(06 30) 123 45 67", "30 123 4567",
        )
        for (a in alakok) for (b in alakok) {
            assertTrue("nem egyezett: '$a' vs '$b'", PhoneNumbers.sameNumber(a, b))
        }
    }

    @Test
    fun `kulonbozo szamok nem egyeznek`() {
        assertFalse(PhoneNumbers.sameNumber("+36 30 123 4567", "+36 30 123 4568"))
        assertFalse(PhoneNumbers.sameNumber("+36 30 123 4567", "+36 20 123 4567"))
    }

    @Test
    fun `a rovid hivoszam nem csonkul`() {
        // takeLast(9)-cel a "112" es a "1818" is onmaga maradna, de a "104" es a
        // "105" egy harom jegyu kulcsot ad - ezert kell, hogy rovid szamnal a
        // TELJES szam legyen a kulcs, kulonben ket segelyhivo egybe esne.
        assertEquals("112", PhoneNumbers.matchKey("112"))
        assertEquals("1818", PhoneNumbers.matchKey("1818"))
        assertFalse(PhoneNumbers.sameNumber("112", "104"))
        assertFalse(PhoneNumbers.sameNumber("1818", "1414"))
    }

    @Test
    fun `az ures szam nem egyezik semmivel, meg ures szammal sem`() {
        // Ket ismeretlen hivo nem ugyanaz az ember. Ha az ures kulcs egyezne
        // onmagaval, minden titkos szam egy nevet kapna a nevjegyzekbol.
        assertFalse(PhoneNumbers.sameNumber("", ""))
        assertFalse(PhoneNumbers.sameNumber("", "+36301234567"))
        assertFalse(PhoneNumbers.sameNumber("ismeretlen", "titkos"))
    }

    @Test
    fun `a kulcs csak szamjegyeket tartalmaz`() {
        for (szam in listOf("+36 30 123 4567", "(06)30/123-45.67", "*101#")) {
            assertTrue("nem csak szamjegy: ${PhoneNumbers.matchKey(szam)}",
                PhoneNumbers.matchKey(szam).all(Char::isDigit))
        }
    }

    @Test
    fun `a hosszu nemzetkozi szam az utolso kilenc jegyre szukul`() {
        assertEquals(9, PhoneNumbers.matchKey("+1 555 010 9999 123").length)
        assertEquals("301234567", PhoneNumbers.matchKey("+36 30 123 4567"))
    }

    @Test
    fun `a tarcsazhatosag elutasitja a szemetet`() {
        assertTrue(PhoneNumbers.isDialable("+36 30 123 4567"))
        assertTrue(PhoneNumbers.isDialable("112"))
        assertTrue(PhoneNumbers.isDialable("*101#"))
        assertFalse(PhoneNumbers.isDialable(""))
        assertFalse(PhoneNumbers.isDialable("   "))
        assertFalse(PhoneNumbers.isDialable("Kata"))
        assertFalse(PhoneNumbers.isDialable("+++"))
    }
}
