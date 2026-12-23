package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSettingsTest {

    @Test
    fun `alapertelmezesben nincs SOS szam, ezert a gomb nem hasznalhato`() {
        // Beegetett szammal a SOS gomb valakit felhivna - csak nem azt, akit kene.
        val alap = LauncherSettings()
        assertEquals("", alap.sosNumber)
        assertFalse("szam nelkul nem szabad hasznalhatonak latszania", alap.sosUsable)
    }

    @Test
    fun `megadott szammal hasznalhato lesz`() {
        assertTrue(LauncherSettings(sosNumber = "+36 30 123 4567").sosUsable)
        assertFalse(LauncherSettings(sosNumber = "   ").sosUsable)
    }

    @Test
    fun `az automatikus fogadas nevre szol`() {
        val b = LauncherSettings(autoAnswerNames = setOf("Kata", "Péter"))
        assertTrue(b.autoAnswers("Kata"))
        assertTrue(b.autoAnswers("Péter"))
        assertFalse(b.autoAnswers("Éva"))
        assertFalse("a res nem lehet ures nevre igaz", b.autoAnswers(""))
    }

    @Test
    fun `alapbol nincs automatikus fogadas`() {
        assertTrue(LauncherSettings().autoAnswerNames.isEmpty())
        assertFalse(LauncherSettings().autoAnswers("Kata"))
    }

    @Test
    fun `a védett mód alapbol be van kapcsolva`() {
        // A launcher azert van, hogy ne lehessen elnyomni; a kikapcsolt védett mód
        // alapertelmezesnek eppen az ellenkezoje.
        assertTrue(LauncherSettings().lockEnabled)
    }

    @Test
    fun `a hosszu nyomas alapbol ki van kapcsolva, de ertelmes ideju`() {
        val alap = LauncherSettings()
        assertFalse(alap.longPressMode)
        assertTrue(alap.longPressMillis >= LauncherSettings.MIN_LONG_PRESS_MS)
        assertTrue(alap.longPressMillis <= LauncherSettings.MAX_LONG_PRESS_MS)
    }

    @Test
    fun `alapbol lehet ujjal gorgetni, de kikapcsolhato`() {
        // Alapbol a megszokott mukodes; a kapcsolo azoknak van, akiket a
        // veletlen huzas megzavar.
        assertTrue(LauncherSettings().fingerScrollEnabled)
        assertFalse(LauncherSettings(fingerScrollEnabled = false).fingerScrollEnabled)
    }

    @Test
    fun `a zarkepernyo alapbol be van kapcsolva`() {
        assertTrue(LauncherSettings().lockScreenEnabled)
    }

    @Test
    fun `a vaku es a kihangositas alapbol ki van kapcsolva`() {
        assertFalse(LauncherSettings().flashEnabled)
        assertFalse(LauncherSettings().autoSpeaker)
        assertTrue("a tarcsan alapbol latszanak a betuk", LauncherSettings().dialpadLetters)
    }
}
