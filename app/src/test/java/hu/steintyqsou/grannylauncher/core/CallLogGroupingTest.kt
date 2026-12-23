package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallLogGroupingTest {

    private fun nem(nev: String, ido: String = "10:00", latott: Boolean = false) =
        CallEntry(
            nev, "+36 30 000 0000", CallDirection.INCOMING,
            missed = true, timeLabel = ido, unseen = !latott,
        )

    private fun be(nev: String, ido: String = "10:00") =
        CallEntry(nev, "+36 30 000 0000", CallDirection.INCOMING, missed = false, timeLabel = ido)

    private fun ki(nev: String, ido: String = "10:00") =
        CallEntry(nev, "+36 30 000 0000", CallDirection.OUTGOING, missed = false, timeLabel = ido)

    @Test
    fun `egymas utani nem fogadott hivasok osszevonodnak`() {
        val sorok = CallLogGrouping.group(listOf(nem("Kata", "13:44"), nem("Kata", "13:31"), nem("Kata", "13:02")))
        assertEquals(1, sorok.size)
        assertEquals(3, sorok[0].count)
        // A LEGUJABB idopont marad lathato, nem a legregebbi.
        assertEquals("13:44", sorok[0].timeLabel)
    }

    @Test
    fun `masik hivo megszakitja a sorozatot`() {
        val sorok = CallLogGrouping.group(listOf(nem("Kata"), nem("Éva"), nem("Kata")))
        assertEquals(3, sorok.size)
        assertEquals(listOf(1, 1, 1), sorok.map { it.count })
    }

    @Test
    fun `fogadott hivas sosem vonodik ossze`() {
        // Ha a fogadottakat is osszevonnank, harom rendes beszelgetesbol egy sor
        // lenne "3 hivas" felirattal - hihetoen nez ki, es hazudik.
        assertEquals(3, CallLogGrouping.group(listOf(be("Kata"), be("Kata"), be("Kata"))).size)
        assertEquals(3, CallLogGrouping.group(listOf(ki("Kata"), ki("Kata"), ki("Kata"))).size)
    }

    @Test
    fun `fogadott hivas nem toldodik egy nem fogadott sorhoz`() {
        val sorok = CallLogGrouping.group(listOf(nem("Kata"), be("Kata")))
        assertEquals(2, sorok.size)
        assertEquals(1, sorok[0].count)
    }

    @Test
    fun `ures lista ures eredmenyt ad`() {
        assertEquals(emptyList<CallLogRow>(), CallLogGrouping.group(emptyList()))
        assertEquals(0, CallLogGrouping.missedCallerCount(emptyList()))
    }

    @Test
    fun `a mar latott nem fogadott hivas nem szamit a jelvenybe`() {
        // Ez a lenyeg: visszahivas utan a hivas a naploban marad, de a piros
        // pottynak el kell tunnie. Korabban nem tunt el.
        assertEquals(0, CallLogGrouping.missedCallerCount(listOf(nem("Kata", latott = true))))
        assertEquals(
            1,
            CallLogGrouping.missedCallerCount(
                listOf(nem("Kata", latott = true), nem("Éva", latott = false))
            ),
        )
    }

    @Test
    fun `a jelveny kulonbozo hivokat szamol, nem hivasokat`() {
        // Kata otszori keresese EGY elintezendo, nem ot.
        val naplo = listOf(nem("Kata"), nem("Kata"), nem("Kata"), nem("Éva"), be("Péter"))
        assertEquals(2, CallLogGrouping.missedCallerCount(naplo))
    }

    @Test
    fun `a fogadott hivas nem szamit a jelvenybe`() {
        assertEquals(0, CallLogGrouping.missedCallerCount(listOf(be("Kata"), ki("Éva"))))
    }

    @Test
    fun `a leiras a darabszamot csak tobbnel irja ki`() {
        val egy = CallLogGrouping.group(listOf(nem("Kata")))[0]
        val ketto = CallLogGrouping.group(listOf(nem("Kata"), nem("Kata")))[0]
        assertEquals("Nem fogadott", CallLogGrouping.describe(egy))
        assertEquals("Nem fogadott · 2 hívás", CallLogGrouping.describe(ketto))
        assertEquals("Bejövő hívás", CallLogGrouping.describe(CallLogGrouping.group(listOf(be("Kata")))[0]))
        assertEquals("Kimenő hívás", CallLogGrouping.describe(CallLogGrouping.group(listOf(ki("Kata")))[0]))
    }

    @Test
    fun `a kedvenc potty csak a meg nem latott hivasra jelenik meg`() {
        // Ez maradt ott orokre: a kedvenc melletti potty magat a "nem fogadott"
        // tenyt nezte, az viszont a naploban mindig igaz marad.
        val szam = "+36 30 123 4567"
        val nemLatott = CallEntry("Kata", szam, CallDirection.INCOMING, true, "10:00", unseen = true)
        val latott = nemLatott.copy(unseen = false)

        assertTrue(CallLogGrouping.hasUnseenMissedFrom(listOf(nemLatott), szam))
        assertFalse(CallLogGrouping.hasUnseenMissedFrom(listOf(latott), szam))
    }

    @Test
    fun `a potty mas alakban irt szamot is felismer`() {
        val naplo = listOf(
            CallEntry("Kata", "+36 30 123 4567", CallDirection.INCOMING, true, "10:00", unseen = true)
        )
        for (alak in listOf("06301234567", "0036301234567", "30 123 4567")) {
            assertTrue("nem ismerte fel: $alak", CallLogGrouping.hasUnseenMissedFrom(naplo, alak))
        }
        assertFalse(CallLogGrouping.hasUnseenMissedFrom(naplo, "+36 20 999 8877"))
    }

    @Test
    fun `a fogadott hivas nem tesz pottyot a kedvencre`() {
        val naplo = listOf(be("Kata"), ki("Kata"))
        assertFalse(CallLogGrouping.hasUnseenMissedFrom(naplo, "+36 30 000 0000"))
    }

    @Test
    fun `a nyil iranya a hivas iranyat koveti`() {
        assertEquals("↙", CallLogGrouping.arrow(CallLogGrouping.group(listOf(nem("Kata")))[0]))
        assertEquals("↙", CallLogGrouping.arrow(CallLogGrouping.group(listOf(be("Kata")))[0]))
        assertEquals("↗", CallLogGrouping.arrow(CallLogGrouping.group(listOf(ki("Kata")))[0]))
    }
}
