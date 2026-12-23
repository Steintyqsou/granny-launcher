package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryLevelTest {

    @Test
    fun `a szazalek a szintbol es a skalabol jon`() {
        assertEquals(50, BatteryLevel.percentOf(level = 50, scale = 100))
        // Van keszulek, ahol a skala nem 100.
        assertEquals(50, BatteryLevel.percentOf(level = 128, scale = 256))
        assertEquals(100, BatteryLevel.percentOf(level = 100, scale = 100))
    }

    @Test
    fun `ertelmetlen adatbol nincs szazalek`() {
        // A rendszer -1-et ad, ha nem tudja. Ebbol 0%-ot szamolni nema hiba:
        // a sav lemerult akkut mutatna egy tele telefonon.
        assertNull(BatteryLevel.percentOf(level = -1, scale = 100))
        assertNull(BatteryLevel.percentOf(level = 50, scale = 0))
        assertNull(BatteryLevel.percentOf(level = 50, scale = -1))
    }

    @Test
    fun `a szazalek nem csuszhat ki a 0-100 kozul`() {
        assertEquals(100, BatteryLevel.percentOf(level = 120, scale = 100))
    }

    @Test
    fun `tizenot szazalekon MAR figyelmeztetunk`() {
        // A hatar bennfoglalo: a felhasznalo "15% vagy az alatt"-ot kert.
        assertTrue(BatteryLevel.isLow(15))
        assertTrue(BatteryLevel.isLow(14))
        assertTrue(BatteryLevel.isLow(0))
    }

    @Test
    fun `toltes kozben nincs piros figyelmeztetes, akkor sem, ha keves`() {
        assertTrue(BatteryLevel.warns(10, charging = false))
        assertFalse(BatteryLevel.warns(10, charging = true))
        assertFalse(BatteryLevel.warns(80, charging = false))
    }

    @Test
    fun `toltonek szamit, ha csatlakoztatva van - tele akkuval is`() {
        assertTrue(BatteryLevel.isCharging(plugged = 1))   // AC
        assertTrue(BatteryLevel.isCharging(plugged = 2))   // USB
        assertFalse(BatteryLevel.isCharging(plugged = 0))
        // -1: a rendszer nem tudja - inkabb nincs toltes, mint hamis villa.
        assertFalse(BatteryLevel.isCharging(plugged = -1))
    }

    @Test
    fun `tizenhat szazaleknal meg nem`() {
        assertFalse(BatteryLevel.isLow(16))
        assertFalse(BatteryLevel.isLow(100))
    }
}
