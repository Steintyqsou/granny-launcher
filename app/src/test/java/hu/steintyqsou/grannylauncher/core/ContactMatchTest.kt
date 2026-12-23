package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class ContactMatchTest {

    private val jakab = Contact("Gipsz Jakab", "+36 30 123 4567", id = 7)
    private val istvan = Contact("Kiss István", "06 1 234 5678", id = 8)
    private val contacts = listOf(jakab, istvan)

    @Test
    fun `a sajat billentyuzet nagybetuivel is megtalalja`() {
        assertEquals(jakab, ContactMatch.byName(contacts, "GIPSZ JAKAB"))
    }

    @Test
    fun `a dupla es a szelso szokoz nem szamit`() {
        assertEquals(jakab, ContactMatch.byName(contacts, "  Gipsz   Jakab "))
    }

    @Test
    fun `a nevreszlet nem egyezes`() {
        // Reszletre egyezve a "Gipsz" beirasa a Jakab szamat toltene ki egy uj,
        // masik Gipsznek.
        assertNull(ContactMatch.byName(contacts, "Gipsz"))
    }

    @Test
    fun `ures nev semmire nem illik`() {
        assertNull(ContactMatch.byName(listOf(Contact("", "1")), "   "))
    }

    @Test
    fun `torok nyelvi beallitas mellett is egyezik az I`() {
        val eredeti = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"))
            assertEquals(istvan, ContactMatch.byName(contacts, "KISS ISTVÁN"))
        } finally {
            Locale.setDefault(eredeti)
        }
    }

    @Test
    fun `az ekezet szamit`() {
        assertNull(ContactMatch.byName(contacts, "Kiss Istvan"))
    }
}
