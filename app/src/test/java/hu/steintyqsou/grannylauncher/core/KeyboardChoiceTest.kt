package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardChoiceTest {

    @Test
    fun `magyarul a kapcsolo dont`() {
        assertFalse(KeyboardChoice.useSystem(setting = false, language = "hu"))
        assertTrue(KeyboardChoice.useSystem(setting = true, language = "hu"))
    }

    @Test
    fun `azsiai nyelvnel mindig a telefon billentyuzete, a kapcsolotol fuggetlenul`() {
        for (nyelv in listOf("zh", "ja", "ko")) {
            assertTrue(nyelv, KeyboardChoice.useSystem(setting = false, language = nyelv))
            assertFalse(nyelv, KeyboardChoice.ownSupported(nyelv))
        }
    }

    @Test
    fun `sajat kiosztas nelkuli nyelvnel sem a magyar betusor jon elo`() {
        // Az orosz felhasznalo kulonben magyar betuket kapna cirill helyett.
        assertTrue(KeyboardChoice.useSystem(setting = false, language = "ru"))
    }

    @Test
    fun `a nyelvkod kis-nagybetuje nem szamit`() {
        assertTrue(KeyboardChoice.ownSupported("HU"))
    }
}
