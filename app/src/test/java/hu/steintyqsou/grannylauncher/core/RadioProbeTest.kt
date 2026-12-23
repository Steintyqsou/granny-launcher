package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioProbeTest {

    @Test
    fun `eletjel nelkul nincs kor`() {
        assertNull(RadioProbe.ageMs(lastMs = 0L, nowMs = 1_000L))
    }

    @Test
    fun `a kor az eltelt ido`() {
        assertEquals(5_000L, RadioProbe.ageMs(lastMs = 1_000L, nowMs = 6_000L))
    }

    @Test
    fun `visszaallitott ora nem ad negativ kort`() {
        // A halozati oraigazitas visszaugorhat; a "-3 masodperce" ertelmetlen.
        assertEquals(0L, RadioProbe.ageMs(lastMs = 6_000L, nowMs = 1_000L))
    }

    @Test
    fun `harom kihagyott eletjel utan halott a kapcsolat`() {
        // Az eletjel 10 mp-enkent jon: egy elkeveredett csomag meg nem riaszt.
        assertTrue(RadioProbe.isAlive(lastHeartbeatMs = 1_000L, nowMs = 11_000L))
        assertTrue(RadioProbe.isAlive(lastHeartbeatMs = 1_000L, nowMs = 36_000L))
        assertFalse(RadioProbe.isAlive(lastHeartbeatMs = 1_000L, nowMs = 37_000L))
    }

    @Test
    fun `eletjel nelkul nem el a kapcsolat`() {
        assertFalse(RadioProbe.isAlive(lastHeartbeatMs = 0L, nowMs = 100_000L))
    }
}
