package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackPolicyTest {

    @Test
    fun `hivas kozben a vissza gomb SEMMIT nem csinal`() {
        // A nema hiba: a nyil "csak" hazavisz - es a nagyi ezzel elveszti a
        // fogadas vagy a bontas gombot, kozben a hivas tovabb fut.
        for (fazis in listOf(CallPhase.RINGING, CallPhase.DIALING, CallPhase.ACTIVE)) {
            for (zar in listOf(true, false)) {
                for (atfedes in listOf(true, false)) {
                    for (itthon in listOf(true, false)) {
                        assertEquals(
                            "$fazis / zar=$zar / atfedes=$atfedes / itthon=$itthon",
                            BackPolicy.Action.NOTHING,
                            BackPolicy.decide(fazis, zar, atfedes, itthon),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `a zarkepernyot nem nyitja ki`() {
        assertEquals(
            BackPolicy.Action.NOTHING,
            BackPolicy.decide(CallPhase.IDLE, lockShowing = true, hasOverlay = true, onHome = false),
        )
    }

    @Test
    fun `a PIN ablakot bezarja`() {
        assertEquals(
            BackPolicy.Action.DISMISS_OVERLAY,
            BackPolicy.decide(CallPhase.IDLE, lockShowing = false, hasOverlay = true, onHome = false),
        )
    }

    @Test
    fun `masik kepernyorol hazavisz`() {
        assertEquals(
            BackPolicy.Action.GO_HOME,
            BackPolicy.decide(CallPhase.IDLE, lockShowing = false, hasOverlay = false, onHome = false),
        )
    }

    @Test
    fun `a kezdolapon nem tortenik semmi`() {
        // Kilepni nem szabad: a launcher a kezdokepernyo, mogotte nincs semmi.
        assertEquals(
            BackPolicy.Action.NOTHING,
            BackPolicy.decide(CallPhase.IDLE, lockShowing = false, hasOverlay = false, onHome = true),
        )
    }

    @Test
    fun `hivas alatt eltunik a navigacios sav`() {
        assertFalse(BackPolicy.hideNavigationBar(CallPhase.IDLE))
        for (fazis in listOf(CallPhase.RINGING, CallPhase.DIALING, CallPhase.ACTIVE)) {
            assertTrue("$fazis alatt latszott a sav", BackPolicy.hideNavigationBar(fazis))
        }
    }

    @Test
    fun `kilepni SEMMILYEN allapotban nem lehet`() {
        // Vegigmegyunk minden allapotparon: nincs olyan kombinacio, ami a
        // launcherbol kifele vinne - GO_HOME a legmesszebb, ameddig eljutunk.
        var hazavisz = 0
        for (fazis in CallPhase.values()) {
            for (zar in listOf(true, false)) {
                for (atfedes in listOf(true, false)) {
                    for (itthon in listOf(true, false)) {
                        val dontes = BackPolicy.decide(fazis, zar, atfedes, itthon)
                        assertTrue(dontes in BackPolicy.Action.values())
                        if (dontes == BackPolicy.Action.GO_HOME) hazavisz++
                    }
                }
            }
        }
        // Pontosan egy eset visz haza: hivas nelkul, zar es atfedes nelkul,
        // nem a kezdolaprol. (2 zar-ertek kozul csak a false, stb.)
        assertEquals(1, hazavisz)
    }
}
