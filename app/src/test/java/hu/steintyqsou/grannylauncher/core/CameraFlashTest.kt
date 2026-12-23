package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraFlashTest {

    @Test
    fun `a gomb korbejar - auto, ki, be, auto`() {
        assertEquals(CameraFlash.OFF, CameraFlash.AUTO.next())
        assertEquals(CameraFlash.ON, CameraFlash.OFF.next())
        assertEquals(CameraFlash.AUTO, CameraFlash.ON.next())
    }

    @Test
    fun `videonal csak a Be vilagit, az Auto nem`() {
        assertTrue(CameraFlash.ON.torchForVideo)
        assertFalse(CameraFlash.AUTO.torchForVideo)
        assertFalse(CameraFlash.OFF.torchForVideo)
    }
}
