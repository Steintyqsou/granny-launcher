package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutgoingCallDelayTest {

    @Test
    fun `kikapcsolva azonnal hiv`() {
        assertEquals(0, OutgoingCallDelay.secondsFor(enabled = false, seconds = 10))
    }

    @Test
    fun `bekapcsolva a beallitott ido`() {
        assertEquals(5, OutgoingCallDelay.secondsFor(enabled = true, seconds = 5))
    }

    @Test
    fun `hibas mentett ertekbol az alapertelmezett lesz`() {
        // A nema hiba: egy 0-ra csuszott ertek "kesleltetesnek" latszana a
        // beallitasokban, kozben azonnal hivna - pont a vedelem nelkul.
        assertEquals(
            OutgoingCallDelay.DEFAULT_SECONDS,
            OutgoingCallDelay.secondsFor(enabled = true, seconds = 0),
        )
        assertEquals(
            OutgoingCallDelay.DEFAULT_SECONDS,
            OutgoingCallDelay.secondsFor(enabled = true, seconds = -3),
        )
        assertEquals(
            OutgoingCallDelay.DEFAULT_SECONDS,
            OutgoingCallDelay.secondsFor(enabled = true, seconds = 999),
        )
    }

    @Test
    fun `a beirt szoveg ellenorzott`() {
        assertEquals(7, OutgoingCallDelay.parseSeconds("7"))
        assertEquals(7, OutgoingCallDelay.parseSeconds(" 7 "))
        assertNull(OutgoingCallDelay.parseSeconds(""))
        assertNull(OutgoingCallDelay.parseSeconds("hat"))
        assertNull(OutgoingCallDelay.parseSeconds("0"))
        assertNull(OutgoingCallDelay.parseSeconds("31"))
        // A telefonszamnal megszokott + jel itt ertelmetlen.
        assertNull(OutgoingCallDelay.parseSeconds("+5"))
    }
}
