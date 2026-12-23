package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TiltTest {

    @Test
    fun `a kamera celforgatasa a CameraX savjai szerint`() {
        assertEquals(0, Tilt.surfaceRotation(0))
        assertEquals(0, Tilt.surfaceRotation(350))
        assertEquals(3, Tilt.surfaceRotation(90))
        assertEquals(2, Tilt.surfaceRotation(180))
        assertEquals(1, Tilt.surfaceRotation(270))
        assertEquals(0, Tilt.surfaceRotation(Tilt.UNKNOWN))
    }

    @Test
    fun `jobbra dontve a tartalom balra fordul, es forditva`() {
        assertEquals(270, Tilt.contentRotation(90, 0))
        assertEquals(90, Tilt.contentRotation(270, 0))
        assertEquals(0, Tilt.contentRotation(5, 270))
    }

    @Test
    fun `a savhataron es laposan fekve a regi ertek marad - nem ugral`() {
        assertEquals(270, Tilt.contentRotation(45, 270))
        assertEquals(0, Tilt.contentRotation(45, 0))
        assertEquals(90, Tilt.contentRotation(Tilt.UNKNOWN, 90))
        // fejjel lefele nem fordit
        assertEquals(0, Tilt.contentRotation(180, 0))
    }

    @Test
    fun `oldalra forditva a meretek helyet cserelnek`() {
        assertTrue(Tilt.isSideways(90))
        assertTrue(Tilt.isSideways(270))
        assertFalse(Tilt.isSideways(0))
        assertFalse(Tilt.isSideways(180))
    }
}
