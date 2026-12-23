package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MissedCallDebtTest {

    @Test
    fun `a letrejott vonal rendezi a tartozast`() {
        assertEquals(
            MissedCallDebt.Action.SETTLE,
            MissedCallDebt.onPhase(CallPhase.ACTIVE, hasPendingCallback = true),
        )
    }

    @Test
    fun `a kicsenges NEM rendezi`() {
        // Ez a lenyeg: tarcsazott, kicsengett, senki nem vette fel. A hivo
        // tovabbra is varja a visszahivast - a jelvenynek maradnia kell.
        assertEquals(
            MissedCallDebt.Action.KEEP,
            MissedCallDebt.onPhase(CallPhase.DIALING, hasPendingCallback = true),
        )
    }

    @Test
    fun `a fel nem vett visszahivas utan a tartozas megmarad`() {
        // A hivas veget ert ACTIVE nelkul: elfelejtjuk a folyamatban levo
        // visszahivast, de a tartozast NEM rendezzuk.
        assertEquals(
            MissedCallDebt.Action.FORGET,
            MissedCallDebt.onPhase(CallPhase.IDLE, hasPendingCallback = true),
        )
    }

    @Test
    fun `visszahivas nelkul semmi nem tortenik`() {
        // Bejovo hivas fogadasa, SOS, barmi mas: nem rendez tartozast.
        for (fazis in CallPhase.values()) {
            assertEquals(
                "$fazis",
                MissedCallDebt.Action.KEEP,
                MissedCallDebt.onPhase(fazis, hasPendingCallback = false),
            )
        }
    }

    @Test
    fun `a naplo megnyitasa nem rendez semmit`() {
        assertFalse(MissedCallDebt.OPENING_LOG_SETTLES)
    }

    @Test
    fun `egy visszahivas EGY hivo tartozasat rendezi`() {
        // A jelveny kulonbozo hivokat szamol. Kata visszahivasa utan Sanyi
        // meg mindig var - kulonben a nagyi ot soha nem hivna vissza.
        val naplo = listOf(
            CallEntry(
                name = "Kata",
                number = "+36301111111",
                direction = CallDirection.INCOMING,
                missed = true,
                timeLabel = "10:00",
                unseen = true,
            ),
            CallEntry(
                name = "Sanyi",
                number = "+36302222222",
                direction = CallDirection.INCOMING,
                missed = true,
                timeLabel = "10:05",
                unseen = true,
            ),
        )
        assertEquals(2, CallLogGrouping.missedCallerCount(naplo))

        val kataVisszahivva = naplo.map {
            if (PhoneNumbers.sameNumber(it.number, "+36301111111")) it.copy(unseen = false) else it
        }
        assertEquals(1, CallLogGrouping.missedCallerCount(kataVisszahivva))
    }
}
