package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class RelativeTimeTest {

    private val budapest: TimeZone = TimeZone.getTimeZone("Europe/Budapest")

    private fun t(ev: Int, honap: Int, nap: Int, ora: Int, perc: Int): Long =
        Calendar.getInstance(budapest, Locale.forLanguageTag("hu-HU")).apply {
            clear()
            set(ev, honap - 1, nap, ora, perc, 0)
        }.timeInMillis

    @Test
    fun `mai idopont oraval jelenik meg`() {
        val most = t(2026, 9, 1, 16, 30)
        assertEquals("14:20", RelativeTime.label(t(2026, 9, 1, 14, 20), most, budapest))
        assertEquals("00:05", RelativeTime.label(t(2026, 9, 1, 0, 5), most, budapest))
    }

    @Test
    fun `a tegnap naptari nap, nem 24 ora`() {
        // Ez a nema hiba: fel egykor a tegnap esti uzenet masfel oras. Eltelt idot
        // merve "ma" lenne - hihetoen nez ki, es rossz.
        val ejjel = t(2026, 9, 2, 0, 30)
        assertEquals("Tegnap", RelativeTime.label(t(2026, 9, 1, 23, 0), ejjel, budapest))
        assertEquals("00:05", RelativeTime.label(t(2026, 9, 2, 0, 5), ejjel, budapest))
    }

    @Test
    fun `a 23 oras kulonbseg lehet tegnapi es lehet mai is`() {
        // Ugyanaz a 23 ora, ket kulonbozo valasz - pontosan ez az, amit az eltelt
        // ido meresevel nem lehet eltalalni.
        val a = t(2026, 9, 2, 23, 0)
        assertEquals("00:00", RelativeTime.label(t(2026, 9, 2, 0, 0), a, budapest))
        val b = t(2026, 9, 2, 0, 30)
        assertEquals("Tegnap", RelativeTime.label(t(2026, 9, 1, 1, 30), b, budapest))
    }

    @Test
    fun `a heten belul a nap neve jelenik meg`() {
        // 2026. szeptember 1. kedd
        val most = t(2026, 9, 4, 12, 0) // pentek
        assertEquals("kedd", RelativeTime.label(t(2026, 9, 1, 9, 0), most, budapest))
        assertEquals("szerda", RelativeTime.label(t(2026, 9, 2, 9, 0), most, budapest))
        assertEquals("Tegnap", RelativeTime.label(t(2026, 9, 3, 9, 0), most, budapest))
    }

    @Test
    fun `a hatodik es hetedik nap kozott valt datumra`() {
        val most = t(2026, 9, 10, 12, 0)
        // 6 nap: meg napnev
        assertEquals("péntek", RelativeTime.label(t(2026, 9, 4, 9, 0), most, budapest))
        // 7 nap: mar datum - a hataron mindket oldalt merjuk
        assertEquals("szept. 3.", RelativeTime.label(t(2026, 9, 3, 9, 0), most, budapest))
    }

    @Test
    fun `regi idopont rovid datumot kap`() {
        val most = t(2026, 9, 1, 12, 0)
        assertEquals("márc. 3.", RelativeTime.label(t(2026, 3, 3, 9, 0), most, budapest))
        assertEquals("dec. 24.", RelativeTime.label(t(2025, 12, 24, 18, 0), most, budapest))
    }

    @Test
    fun `jovobeli idopontot mainak vesz, nem negativ napnak`() {
        // Elallitodott ora vagy halozati idobelyeg konnyen a jovobe kerul; ilyenkor
        // egy negativ napszam a napnev-tombbol indexelne ki.
        val most = t(2026, 9, 1, 12, 0)
        assertEquals("14:00", RelativeTime.label(t(2026, 9, 1, 14, 0), most, budapest))
        assertEquals("09:00", RelativeTime.label(t(2027, 1, 1, 9, 0), most, budapest))
        assertEquals(0L, RelativeTime.dayDifference(t(2030, 1, 1, 0, 0), most, budapest))
    }

    @Test
    fun `az idozona valtasa atviheti masik napra`() {
        // 2026-09-02 00:30 Budapesten = 2026-09-01 22:30 UTC-ben: mas nap.
        val most = t(2026, 9, 2, 0, 30)
        val uzenet = t(2026, 9, 1, 23, 0)
        assertEquals("Tegnap", RelativeTime.label(uzenet, most, budapest))
        assertEquals("21:00", RelativeTime.label(uzenet, most, TimeZone.getTimeZone("UTC")))
    }

    @Test
    fun `a napkulonbseg atmegy a honap- es evhataron`() {
        val most = t(2026, 1, 1, 10, 0)
        assertEquals(1L, RelativeTime.dayDifference(t(2025, 12, 31, 23, 59), most, budapest))
        assertEquals("Tegnap", RelativeTime.label(t(2025, 12, 31, 23, 59), most, budapest))
    }
}
