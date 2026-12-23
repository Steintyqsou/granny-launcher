package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockPolicyTest {

    private val sajat = "hu.steintyqsou.grannylauncher"

    @Test
    fun `az allapotot az orzo adja`() {
        assertEquals(LockState.LOCKED, LockPolicy.stateOf(guardRunning = true))
        assertEquals(LockState.UNMANAGED, LockPolicy.stateOf(guardRunning = false))
    }

    @Test
    fun `az engedelyezettek kozt mindig ott a sajat csomag`() {
        // Nelkule az orzo a launchert is kidobna - vegtelen korben.
        assertTrue(sajat in LockPolicy.allowedPackages(sajat))
        assertTrue(sajat in LockPolicy.allowedPackages(sajat, setOf("com.android.chrome")))
    }

    @Test
    fun `az engedelyezettek kozt ott a telefonalas szolgaltatasa`() {
        val lista = LockPolicy.allowedPackages(sajat)
        assertTrue("hianyzik a telecom", "com.android.server.telecom" in lista)
        assertTrue("hianyzik a telefon", "com.android.phone" in lista)
        for (csomag in LockPolicy.TELEPHONY_PACKAGES) {
            assertTrue("hianyzik: $csomag", csomag in lista)
        }
    }

    @Test
    fun `az engedelykeres es a szerepkor-valaszto nem dobhato ki`() {
        // Elso inditaskor a launcher engedelyt ker: ha az orzo ezt a
        // parbeszedet kidobna, a nevjegyek es a hivasnaplo soha nem toltodne be.
        val lista = LockPolicy.allowedPackages(sajat)
        assertTrue("com.android.packageinstaller" in lista)
        assertTrue("com.google.android.permissioncontroller" in lista)
        assertTrue("a kezdokepernyo-valaszto (android) hianyzik", "android" in lista)
    }

    @Test
    fun `a rendszer tarcsazojanak felulete NINCS az engedelyezettek kozt`() {
        // A hivast a launcher sajat kepernyoje kezeli. Ha a megszokott
        // hivasfelulet fole ugrana, a nagyi ket kulonbozo kepernyot latna.
        val lista = LockPolicy.allowedPackages(sajat)
        for (csomag in LockPolicy.DIALER_UI_PACKAGES) {
            assertFalse("nem szabad a listan lennie: $csomag", csomag in lista)
        }
    }

    @Test
    fun `a szolgaltatas es a felulet nem fedi at egymast`() {
        assertTrue(
            LockPolicy.TELEPHONY_PACKAGES.intersect(LockPolicy.DIALER_UI_PACKAGES).isEmpty()
        )
    }

    @Test
    fun `a rendszer beallitasai NINCSENEK az engedelyezettek kozt`() {
        // Onnan kapcsolhato ki maga az orzo.
        assertFalse("com.android.settings" in LockPolicy.allowedPackages(sajat))
    }

    @Test
    fun `a megnyitas mindig zar, ha az orzo fut`() {
        assertTrue(LockPolicy.shouldLockOnStart(LockState.LOCKED))
    }

    @Test
    fun `orzo nelkul nem probalkozunk`() {
        assertFalse(LockPolicy.shouldLockOnStart(LockState.UNMANAGED))
    }
}
