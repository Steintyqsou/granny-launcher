package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollStepTest {

    @Test
    fun `egy koppintas csak kicsit visz, nem egy egesz oldalt`() {
        // Ez a lenyeg: rakoppintva ne ugorjon. Egy 1200 pixeles listaablaknal a
        // teljes lap 1200 lenne - itt joval kevesebbnek kell lennie.
        val lepes = ScrollStep.tapDistance(1200)
        assertTrue("tul nagyot ugrik: $lepes", lepes < 1200 / 3)
        assertEquals(ScrollStep.MAX_TAP_PX, lepes)
    }

    @Test
    fun `kis kepernyon is lathatoan mozdul`() {
        assertTrue(ScrollStep.tapDistance(100) >= ScrollStep.MIN_TAP_PX)
        assertTrue(ScrollStep.tapDistance(1) >= ScrollStep.MIN_TAP_PX)
    }

    @Test
    fun `ertelmetlen magassagra sem ad nullat vagy negativot`() {
        // Merés elott a nezet magassaga 0 - ilyenkor a nulla lepes azt jelentene,
        // hogy a gomb nem csinal semmit, es a felhasznalo ujra meg ujra nyomna.
        for (h in listOf(0, -1, -1000)) {
            assertEquals(ScrollStep.MIN_TAP_PX, ScrollStep.tapDistance(h))
        }
        for (h in 0..2000 step 37) {
            assertTrue("h=$h eseten nem pozitiv", ScrollStep.tapDistance(h) > 0)
        }
    }

    @Test
    fun `a lepes a hatarok kozott marad`() {
        for (h in 0..4000 step 53) {
            val lepes = ScrollStep.tapDistance(h)
            assertTrue("h=$h: $lepes < min", lepes >= ScrollStep.MIN_TAP_PX)
            assertTrue("h=$h: $lepes > max", lepes <= ScrollStep.MAX_TAP_PX)
        }
    }

    @Test
    fun `a nyomva tartas sokkal finomabb, mint a koppintas`() {
        assertTrue(ScrollStep.HOLD_PX_PER_FRAME < ScrollStep.MIN_TAP_PX)
        assertTrue(ScrollStep.HOLD_DELAY_MS > 0)
    }

    @Test
    fun `hosszu nyomas utan az elengedes nem ugrik`() {
        assertTrue(ScrollStep.stepsOnRelease(0))
        assertTrue(ScrollStep.stepsOnRelease(ScrollStep.TAP_MAX_MS - 1))
        assertFalse(ScrollStep.stepsOnRelease(ScrollStep.TAP_MAX_MS))
        assertFalse(ScrollStep.stepsOnRelease(5_000))
        // Az orara nem lehet hagyatkozni: visszaallitott idonel se ugorjon.
        assertFalse(ScrollStep.stepsOnRelease(-1))
    }

    @Test
    fun `a gorgetes nem fut tul a lista vegen`() {
        // Tulfutva a lista utolso eleme kicsuszna a kepbol, es a felhasznalo azt
        // hinne, elfogytak a nevek.
        assertEquals(0, ScrollStep.clampOffset(-50, 1000, 400))
        assertEquals(600, ScrollStep.clampOffset(900, 1000, 400))
        assertEquals(300, ScrollStep.clampOffset(300, 1000, 400))
    }

    @Test
    fun `a lista rovidebb mint az ablak - nincs hova gorgetni`() {
        assertEquals(0, ScrollStep.clampOffset(200, 300, 800))
        assertEquals(0, ScrollStep.clampOffset(0, 0, 800))
    }
}
