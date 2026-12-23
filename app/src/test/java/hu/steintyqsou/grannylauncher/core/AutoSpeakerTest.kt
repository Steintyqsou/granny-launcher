package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoSpeakerTest {

    @Test
    fun `pontosan egy masodperc a keses`() {
        // A felhasznalo eloszor harom masodpercet kert, majd - miutan hasznalta -
        // egyet: harom masodperc alatt a nagyi mar beleszolt a telefonba, es a
        // masik fel nem hallotta. Ha ez elcsuszik, itt bukik el, nem a telefonon.
        assertEquals(1_000L, AutoSpeaker.DELAY_MS)
    }

    @Test
    fun `a vonal letrejottekor utemez, ha kertek`() {
        assertEquals(
            AutoSpeaker.Action.SCHEDULE,
            AutoSpeaker.decide(CallPhase.ACTIVE, requested = true, alreadyScheduled = false),
        )
    }

    @Test
    fun `kicsenges kozben nem UTEMEZ, hanem azonnal kapcsol`() {
        // A szabaly 2026-09-05-en valtozott: a felhasznalo szerint kimeno
        // hivasnal a hivas kezdete a KICSENGES, tehat ott mar szoljon a
        // hangszoro. Az utemezes viszont tovabbra sem itt tortenik: azt a vonal
        // letrejotte inditja, mert a rendszer akkor allitja vissza a
        // hangutvonalat.
        assertEquals(
            AutoSpeaker.Action.NOTHING,
            AutoSpeaker.decide(CallPhase.DIALING, requested = true, alreadyScheduled = false),
        )
        assertTrue(
            AutoSpeaker.switchNowForDialing(
                CallPhase.DIALING, requested = true, alreadyOn = false,
            )
        )
    }

    @Test
    fun `csengeskor meg nem utemez`() {
        // Csengeskor nincs vonal: az akkor atkapcsolt hangszorot a rendszer a
        // hivas felepulesekor visszaallitja fulhallgatora, es a hivas nema marad.
        assertEquals(
            AutoSpeaker.Action.NOTHING,
            AutoSpeaker.decide(CallPhase.RINGING, requested = true, alreadyScheduled = false),
        )
        assertTrue(AutoSpeaker.shouldWait(CallPhase.RINGING))
        assertTrue(AutoSpeaker.shouldWait(CallPhase.IDLE))
        assertFalse(AutoSpeaker.shouldWait(CallPhase.ACTIVE))
    }

    @Test
    fun `keres nelkul sosem utemez`() {
        for (fazis in CallPhase.values()) {
            val d = AutoSpeaker.decide(fazis, requested = false, alreadyScheduled = false)
            assertEquals("$fazis eseten utemezett keres nelkul", AutoSpeaker.Action.NOTHING, d)
        }
    }

    @Test
    fun `nem utemez ketszer`() {
        assertEquals(
            AutoSpeaker.Action.NOTHING,
            AutoSpeaker.decide(CallPhase.ACTIVE, requested = true, alreadyScheduled = true),
        )
    }

    @Test
    fun `a hivas vege visszavonja a fuggoben levo kapcsolast`() {
        // Ez az a nema hiba, ami miatt ez az osztaly letezik: ha a masik fel
        // egy masodperc utan leteszi, a beutemezett kapcsolas ket masodperccel
        // KESOBB futna le - a hangszoro bekapcsolna hivas nelkul.
        assertEquals(
            AutoSpeaker.Action.CANCEL,
            AutoSpeaker.decide(CallPhase.IDLE, requested = true, alreadyScheduled = true),
        )
        assertEquals(
            AutoSpeaker.Action.CANCEL,
            AutoSpeaker.decide(CallPhase.IDLE, requested = false, alreadyScheduled = true),
        )
    }

    @Test
    fun `a hivas vege utemezes nelkul nem csinal semmit`() {
        assertEquals(
            AutoSpeaker.Action.NOTHING,
            AutoSpeaker.decide(CallPhase.IDLE, requested = true, alreadyScheduled = false),
        )
    }

    @Test
    fun `a teljes automatikus fogadas menete`() {
        // csenges -> vonal -> vege, vegig kert kihangositassal
        var utemezve = false
        assertEquals(
            AutoSpeaker.Action.NOTHING,
            AutoSpeaker.decide(CallPhase.RINGING, true, utemezve),
        )

        val vonal = AutoSpeaker.decide(CallPhase.ACTIVE, true, utemezve)
        assertEquals(AutoSpeaker.Action.SCHEDULE, vonal)
        utemezve = true

        // Kozben tobb ACTIVE ertesites is erkezhet: ne utemezzen ujra.
        assertEquals(
            AutoSpeaker.Action.NOTHING,
            AutoSpeaker.decide(CallPhase.ACTIVE, true, utemezve),
        )

        assertEquals(
            AutoSpeaker.Action.CANCEL,
            AutoSpeaker.decide(CallPhase.IDLE, true, utemezve),
        )
    }

    @Test
    fun `kimeno hivasnal mar a kicsengesnel kapcsol`() {
        // A felhasznalo igy kerte: kimenonel a hivas kezdete a KICSENGES. A
        // nagyi elindítja a hivast es maga ele teszi a telefont - ha csak a
        // felvetel utan szolalna meg, nem tudna, tortenik-e barmi.
        assertTrue(
            AutoSpeaker.switchNowForDialing(
                CallPhase.DIALING, requested = true, alreadyOn = false,
            )
        )
    }

    @Test
    fun `a kicsenges-kapcsolas csak EGYSZER tortenik`() {
        // A hivasfigyelo minden allapotvaltasnal lefut; ismetelve minden
        // csomagra ujra atkapcsolna a hangutvonalat.
        assertFalse(
            AutoSpeaker.switchNowForDialing(
                CallPhase.DIALING, requested = true, alreadyOn = true,
            )
        )
    }

    @Test
    fun `keres nelkul a kicsengesnel sem kapcsol`() {
        assertFalse(
            AutoSpeaker.switchNowForDialing(
                CallPhase.DIALING, requested = false, alreadyOn = false,
            )
        )
    }

    @Test
    fun `bejovo csengesnel NEM kapcsol`() {
        // Bejovo hivasnal nincs vonal: nincs mit hallani, es a fulhoz emelt
        // telefonnal a hangszoro egyenesen zavaro lenne.
        for (fazis in listOf(CallPhase.RINGING, CallPhase.IDLE, CallPhase.ACTIVE)) {
            assertFalse(
                "$fazis",
                AutoSpeaker.switchNowForDialing(fazis, requested = true, alreadyOn = false),
            )
        }
    }

    @Test
    fun `a vonal letrejotte utan ATTOL FUGGETLENUL ujra kapcsol`() {
        // A rendszer a felepuleskor visszaallitja a hangutvonalat: a
        // kicsengesnel bekapcsolt hangszoro elveszne. Ezert az ACTIVE-nal is
        // utemezunk - ez a ket kapcsolas egyutt ad hangot vegig.
        assertEquals(
            AutoSpeaker.Action.SCHEDULE,
            AutoSpeaker.decide(CallPhase.ACTIVE, requested = true, alreadyScheduled = false),
        )
    }

    @Test
    fun `kicsengesnel mar nem varunk`() {
        assertFalse(AutoSpeaker.shouldWait(CallPhase.DIALING))
        assertFalse(AutoSpeaker.shouldWait(CallPhase.ACTIVE))
        assertTrue(AutoSpeaker.shouldWait(CallPhase.RINGING))
        assertTrue(AutoSpeaker.shouldWait(CallPhase.IDLE))
    }
}
