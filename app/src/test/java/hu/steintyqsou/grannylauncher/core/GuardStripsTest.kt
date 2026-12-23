package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A felső csík és az alsó sáv kapcsolói. */
class GuardStripsTest {

    private fun strips(bar: GuardPolicy.BottomBar, foreign: Boolean, top: Boolean = true) =
        GuardPolicy.strips(
            active = true, callPhase = CallPhase.IDLE, hasNavigationBar = true,
            foreignAppInFront = foreign, topStrip = top, bottomBar = bar,
        )

    @Test
    fun `alapbol nincs also sav, a felso csik marad`() {
        val s = LauncherSettings()
        assertEquals(GuardPolicy.BottomBar.OFF, s.bottomBar)
        assertTrue(s.topStripEnabled)
        val st = strips(s.bottomBar, foreign = true)
        assertEquals(GuardPolicy.Strips(top = true, bottom = false, homeBar = false), st)
    }

    @Test
    fun `felso csik kikapcsolhato`() {
        assertFalse(strips(GuardPolicy.BottomBar.OFF, foreign = false, top = false).top)
    }

    @Test
    fun `vekony sav csak idegen appban, es nem takar`() {
        val bent = strips(GuardPolicy.BottomBar.THIN, foreign = false)
        assertFalse(bent.homeBar)
        assertFalse(bent.bottom)
        val kint = strips(GuardPolicy.BottomBar.THIN, foreign = true)
        assertTrue(kint.homeBar)
        assertTrue(kint.homeBarThin)
        assertFalse(kint.bottom)
    }

    @Test
    fun `nagy sav a regi mukodes`() {
        val kint = strips(GuardPolicy.BottomBar.LARGE, foreign = true)
        assertTrue(kint.homeBar)
        assertFalse(kint.homeBarThin)
        val bent = strips(GuardPolicy.BottomBar.LARGE, foreign = false)
        assertTrue(bent.bottom)
    }

    @Test
    fun `hivas alatt nincs also sav`() {
        val st = GuardPolicy.strips(
            active = true, callPhase = CallPhase.RINGING, hasNavigationBar = true,
            foreignAppInFront = true, bottomBar = GuardPolicy.BottomBar.THIN,
        )
        assertFalse(st.homeBar)
    }
}
