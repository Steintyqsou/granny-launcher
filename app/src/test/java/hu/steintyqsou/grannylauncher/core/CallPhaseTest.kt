package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallPhaseTest {

    @Test
    fun `a tarcsazas kulon allapot, nem vonal`() {
        // Ez a lenyeg: az Android OFFHOOK-ja kimeno hivasnal mar a tarcsazaskor
        // megjelenik. Ha a DIALING nem lenne kulon, a vonalido a kicsenges alatt
        // indulna, es a kihangositas azelott kapcsolna, hogy barki beleszolna.
        assertEquals(4, CallPhase.values().size)
        assertTrue(CallPhase.DIALING in CallPhase.values())
        assertTrue(CallPhase.ACTIVE in CallPhase.values())
    }

    @Test
    fun `felvetel nelkul nincs vonalido`() {
        assertEquals(0L, CallTiming.elapsed(connectTimeMillis = 0L, nowMillis = 1_000_000L))
        assertFalse(CallTiming.isConnected(0L))
    }

    @Test
    fun `felvetel utan telik az ido`() {
        assertEquals(7_000L, CallTiming.elapsed(1_000_000L, 1_007_000L))
        assertTrue(CallTiming.isConnected(1_000_000L))
    }

    @Test
    fun `az oraugras nem ad negativ vonalidot`() {
        // Halozati oraigazitas menet kozben visszaugorhat; onnan a szamlalo
        // "-1:-7"-et irna, ami hihetoen nez ki es semmit nem jelent.
        assertEquals(0L, CallTiming.elapsed(1_000_000L, 999_000L))
        assertEquals(0L, CallTiming.elapsed(1_000_000L, 0L))
    }

    @Test
    fun `negativ vagy ertelmetlen idobelyeg nem szamit felvetelnek`() {
        for (t in listOf(0L, -1L, -1_000_000L)) {
            assertFalse("t=$t", CallTiming.isConnected(t))
            assertEquals("t=$t", 0L, CallTiming.elapsed(t, 2_000_000L))
        }
    }
}
