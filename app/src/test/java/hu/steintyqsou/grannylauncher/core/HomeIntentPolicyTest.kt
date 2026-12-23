package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeIntentPolicyTest {

    @Test
    fun `a HOME gomb hazavisz, ha nincs hivas`() {
        assertTrue(HomeIntentPolicy.shouldGoHome(fromHomeButton = true, phase = CallPhase.IDLE))
    }

    @Test
    fun `hivas kozben SEMMI nem visz haza`() {
        // Ez volt a sulyos hiba: csengeskor a sajat ebresztesunk ujraindította az
        // Activityt, az pedig hazalepett - a hivaskepernyo egy pillanatra
        // felvillant, majd eltunt.
        for (fazis in listOf(CallPhase.RINGING, CallPhase.DIALING, CallPhase.ACTIVE)) {
            assertFalse("$fazis alatt hazalepett", HomeIntentPolicy.shouldGoHome(true, fazis))
            assertFalse("$fazis alatt hazalepett", HomeIntentPolicy.shouldGoHome(false, fazis))
        }
    }

    @Test
    fun `a sajat ujrainditas nem visz haza`() {
        // A csengeskori ebresztes nem a HOME gombtol jon: nem szabad hazavinnie.
        assertFalse(HomeIntentPolicy.shouldGoHome(fromHomeButton = false, phase = CallPhase.IDLE))
    }

    @Test
    fun `minden allapotparra van egyertelmu valasz`() {
        var hazavisz = 0
        for (gomb in listOf(true, false)) {
            for (fazis in CallPhase.values()) {
                if (HomeIntentPolicy.shouldGoHome(gomb, fazis)) hazavisz++
            }
        }
        // Pontosan EGY eset visz haza: HOME gomb, hivas nelkul.
        assertTrue("tul sok eset visz haza: $hazavisz", hazavisz == 1)
    }

    @Test
    fun `elalvas utan a kezdolapon ebred`() {
        // A gondozo feloldja a zarat, es rogton atadja a telefont: ami
        // kepernyo nyitva maradt (beallitasok, uzenetiras), az nem oda valo.
        assertTrue(HomeIntentPolicy.shouldGoHomeAfterSleep(CallPhase.IDLE))
    }

    @Test
    fun `hivas kozbeni kepernyo-lekapcsolas nem visz haza`() {
        // A bekapcsologomb hivas kozben is lekapcsolhatja a kijelzot. Ha ez
        // hazavinne, a nagyi elvesztene a bontas - vagy a fogadas - gombjat.
        for (fazis in listOf(CallPhase.RINGING, CallPhase.DIALING, CallPhase.ACTIVE)) {
            assertFalse("$fazis alatt hazalepett", HomeIntentPolicy.shouldGoHomeAfterSleep(fazis))
        }
    }
}
