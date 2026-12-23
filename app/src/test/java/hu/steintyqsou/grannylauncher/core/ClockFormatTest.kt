package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class ClockFormatTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val budapest = TimeZone.getTimeZone("Europe/Budapest")

    /** 2019-12-30 13:05:00 UTC — hetfo, az ISO 2020-as ev 1. hetenek elso napja. */
    private val karacsonyUtan = 1_577_711_100_000L

    @Test
    fun `24 oras alakot ir, nem 12 orasat`() {
        // "hh" mintaval ebbol "01:05" lenne, ami tokeletesen hihetoen nez ki.
        assertEquals("13:05", ClockFormat.time(karacsonyUtan, utc))
    }

    @Test
    fun `ejfel es del nem mosodik ossze`() {
        val ejfel = 1_577_664_000_000L      // 2019-12-30 00:00 UTC
        val del = 1_577_707_200_000L        // 2019-12-30 12:00 UTC
        assertEquals("00:00", ClockFormat.time(ejfel, utc))
        assertEquals("12:00", ClockFormat.time(del, utc))
        assertNotEquals(ClockFormat.time(ejfel, utc), ClockFormat.time(del, utc))
    }

    @Test
    fun `naptari evet ir, nem het-evet`() {
        // "YYYY" mintaval 2020 lenne — ez az a hiba, ami evente harom napig el.
        val datum = ClockFormat.date(karacsonyUtan, utc)
        assertTrue("2019-et vartunk, kaptuk: $datum", datum.contains("2019"))
        assertFalse("2020 nem szerepelhet: $datum", datum.contains("2020"))
    }

    @Test
    fun `a megadott idozonat hasznalja, nem a rendszeret`() {
        // 2019-12-30 23:30 UTC = 2019-12-31 00:30 Budapesten: mas nap, mas ora.
        val ejjel = 1_577_748_600_000L
        assertEquals("23:30", ClockFormat.time(ejjel, utc))
        assertEquals("00:30", ClockFormat.time(ejjel, budapest))
        assertTrue(ClockFormat.date(ejjel, utc).contains("30"))
        assertTrue(ClockFormat.date(ejjel, budapest).contains("31"))
    }

    @Test
    fun `magyarul irja a honapot es a napot`() {
        val datum = ClockFormat.date(karacsonyUtan, utc)
        assertTrue("magyar honapnevet vartunk: $datum", datum.contains("december"))
        assertTrue("magyar napnevet vartunk: $datum", datum.contains("hétfő"))
    }

    @Test
    fun `a percvaltasig hatralevo ido mindig 1 es 60000 kozott van`() {
        assertEquals(60_000L, ClockFormat.millisUntilNextMinute(0L))
        assertEquals(30_000L, ClockFormat.millisUntilNextMinute(30_000L))
        assertEquals(1L, ClockFormat.millisUntilNextMinute(59_999L))
        assertEquals(60_000L, ClockFormat.millisUntilNextMinute(120_000L))
    }

    @Test
    fun `1970 elotti idopontra sem ad nullat vagy negativot`() {
        // Sima `% 60000` negativ szamra negativat ad, es a Handler azonnal,
        // vegtelen ciklusban ujra futna. Nincs kivetel, csak forro CPU.
        for (t in listOf(-1L, -30_000L, -59_999L, -60_000L, -60_001L, -123_456_789L)) {
            val vart = ClockFormat.millisUntilNextMinute(t)
            assertTrue("t=$t eseten $vart nem esik (0, 60000]-be", vart in 1L..60_000L)
        }
        assertEquals(1L, ClockFormat.millisUntilNextMinute(-1L))
        assertEquals(60_000L, ClockFormat.millisUntilNextMinute(-60_000L))
    }
}
