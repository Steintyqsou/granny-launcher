package hu.steintyqsou.grannylauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenBackTest {

    @Test
    fun `almenubol a beallitasok fooldalara visz, nem haza`() {
        for (s in listOf(Screen.SETTINGS_CALL, Screen.SETTINGS_HANDLING, Screen.SETTINGS_RADIO)) {
            assertEquals(s.name, Screen.SETTINGS, s.backTarget())
        }
    }

    @Test
    fun `a reszletes kepernyok a sajat almenujukbe ternek vissza`() {
        assertEquals(Screen.SETTINGS_CALL, Screen.AUTO_ANSWER.backTarget())
        assertEquals(Screen.SETTINGS_RADIO, Screen.REMOTE.backTarget())
        assertEquals(Screen.CAMERA, Screen.GALLERY.backTarget())
        assertEquals(Screen.HOME, Screen.CAMERA.backTarget())
    }

    @Test
    fun `a beallitasok fooldala es minden mas a kezdolapra visz`() {
        assertEquals(Screen.HOME, Screen.SETTINGS.backTarget())
        assertEquals(Screen.HOME, Screen.PHONE.backTarget())
        assertEquals(Screen.HOME, Screen.HOME.backTarget())
    }
}
