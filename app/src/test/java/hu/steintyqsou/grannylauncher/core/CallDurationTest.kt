package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallDurationTest {

    @Test
    fun `a masodperc ket jegyu, a perc nem`() {
        // "0:7" hihetoen nez ki es rossz; a "0:07" az, amit mindenki var.
        assertEquals("0:00", CallDuration.format(0))
        assertEquals("0:07", CallDuration.format(7_000))
        assertEquals("0:59", CallDuration.format(59_999))
        assertEquals("1:00", CallDuration.format(60_000))
        assertEquals("9:05", CallDuration.format(9 * 60_000 + 5_000))
    }

    @Test
    fun `egy oran tul nem esik vissza nullara`() {
        // Ha a percre is `% 60` helyett sima osztas menne - vagy forditva -, a
        // hosszu hivas ideje csendben ujraindulna.
        assertEquals("59:59", CallDuration.format(59 * 60_000 + 59_000))
        assertEquals("1:00:00", CallDuration.format(3_600_000))
        assertEquals("1:02:03", CallDuration.format(3_600_000 + 2 * 60_000 + 3_000))
        assertEquals("2:00:00", CallDuration.format(7_200_000))
    }

    @Test
    fun `a perc az oran belul marad`() {
        val s = CallDuration.format(3_600_000 + 61_000)
        assertEquals("1:01:01", s)
    }

    @Test
    fun `negativ ido nullanak latszik, nem minusznak`() {
        for (t in listOf(-1L, -1_000L, -999_999L)) {
            assertEquals("negativ bemenet: $t", "0:00", CallDuration.format(t))
        }
    }

    @Test
    fun `a masodperc lefele kerekit, nem felfele`() {
        // 1999 ms az meg az elso masodperc: felfele kerekitve a szamlalo egy
        // masodperccel elorebb jarna, mint a valosag.
        assertEquals("0:01", CallDuration.format(1_999))
        assertEquals("0:02", CallDuration.format(2_000))
    }

    @Test
    fun `a kovetkezo masodpercig hatralevo ido mindig 1 es 1000 kozott van`() {
        assertEquals(1_000L, CallDuration.millisUntilNextSecond(0))
        assertEquals(500L, CallDuration.millisUntilNextSecond(500))
        assertEquals(1L, CallDuration.millisUntilNextSecond(999))
        assertEquals(1_000L, CallDuration.millisUntilNextSecond(1_000))
        for (t in listOf(-1L, -500L, -1_000L, -1_001L)) {
            val v = CallDuration.millisUntilNextSecond(t)
            assertTrue("t=$t eseten $v nem esik (0, 1000]-be", v in 1L..1_000L)
        }
    }

    @Test
    fun `a szamlalo monoton no`() {
        var elozo = ""
        for (mp in 0..7300 step 37) {
            val most = CallDuration.format(mp * 1000L)
            assertTrue("ures ${mp}mp-nel", most.isNotEmpty())
            elozo = most
        }
        assertEquals("2:01:40", CallDuration.format(7300 * 1000L))
    }
}
