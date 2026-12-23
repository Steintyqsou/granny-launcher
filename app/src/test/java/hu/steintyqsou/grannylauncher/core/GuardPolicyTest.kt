package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Az őrző döntései. A néma hibák, amiket megfog: a launcher önmagát dobja ki;
 * a rendszer zárképernyője visszacsukódik és a telefon feloldhatatlan; a
 * hangerő-panel miatt a rejtett admin-belépő nem működik; hívás alatt a csík
 * letakarja a bontás gombot.
 */
class GuardPolicyTest {

    private val sajat = "hu.steintyqsou.grannylauncher"
    private val engedett = LockPolicy.allowedPackages(sajat)

    private fun dont(
        pkg: String,
        cls: String = "$pkg.MainActivity",
        isActivity: Boolean = true,
        active: Boolean = true,
        keyguard: Boolean = false,
    ) = GuardPolicy.decide(active, keyguard, sajat, engedett, pkg, cls, isActivity)

    @Test
    fun `admin modban es kikapcsolt vedett modnal szunetel`() {
        assertTrue(GuardPolicy.active(lockEnabled = true, adminMode = false))
        assertFalse(GuardPolicy.active(lockEnabled = true, adminMode = true))
        assertFalse(GuardPolicy.active(lockEnabled = false, adminMode = false))
        assertEquals(GuardPolicy.Verdict.ALLOW, dont("com.android.settings", active = false))
    }

    @Test
    fun `idegen app kidobva`() {
        assertEquals(GuardPolicy.Verdict.GO_HOME, dont("com.android.settings"))
        assertEquals(GuardPolicy.Verdict.GO_HOME, dont("com.android.chrome"))
        // A rendszer tarcsazoja se ugorjon a sajat hivaskepernyo fole.
        assertEquals(GuardPolicy.Verdict.GO_HOME, dont("com.android.dialer"))
    }

    @Test
    fun `a launcher sajat magat nem dobja ki`() {
        assertEquals(GuardPolicy.Verdict.ALLOW, dont(sajat))
        assertEquals(GuardPolicy.Verdict.ALLOW, dont(""))
    }

    @Test
    fun `a telefonalas es az engedelykeres maradhat`() {
        assertEquals(GuardPolicy.Verdict.ALLOW, dont("com.android.server.telecom"))
        assertEquals(GuardPolicy.Verdict.ALLOW, dont("com.android.packageinstaller"))
    }

    @Test
    fun `parbeszedablak es billentyuzet nem Activity - marad`() {
        assertEquals(
            GuardPolicy.Verdict.ALLOW,
            dont("com.android.inputmethod.latin", "android.inputmethodservice.SoftInputWindow", isActivity = false),
        )
    }

    @Test
    fun `az ertesitesi sav visszacsukva`() {
        assertEquals(
            GuardPolicy.Verdict.COLLAPSE,
            dont(GuardPolicy.SYSTEM_UI, "android.widget.FrameLayout", isActivity = false),
        )
    }

    @Test
    fun `a hangero-panel marad - azon a gombon van az admin-belepo`() {
        assertEquals(
            GuardPolicy.Verdict.ALLOW,
            dont(GuardPolicy.SYSTEM_UI, "com.android.systemui.volume.VolumeDialogImpl\$CustomDialog", isActivity = false),
        )
    }

    @Test
    fun `lezart telefonon semmit nem csukunk vissza`() {
        // A zarkepernyo (SIM PIN is) a systemui resze - visszacsukva a
        // telefont soha nem lehetne feloldani.
        assertEquals(
            GuardPolicy.Verdict.ALLOW,
            dont(GuardPolicy.SYSTEM_UI, "android.widget.FrameLayout", isActivity = false, keyguard = true),
        )
        assertEquals(GuardPolicy.Verdict.ALLOW, dont("com.android.chrome", keyguard = true))
    }

    @Test
    fun `hivas alatt az also csik nincs kint`() {
        // A hivaskepernyo lenyulik a kepernyo aljaig: a csik a bontast takarna.
        for (fazis in listOf(CallPhase.RINGING, CallPhase.DIALING, CallPhase.ACTIVE)) {
            val csikok = GuardPolicy.strips(active = true, callPhase = fazis, hasNavigationBar = true)
            assertTrue("a felso csik hianyzik: $fazis", csikok.top)
            assertFalse("az also csik kint maradt: $fazis", csikok.bottom)
        }
        val alap = GuardPolicy.strips(active = true, callPhase = CallPhase.IDLE, hasNavigationBar = true)
        assertTrue(alap.top && alap.bottom)
    }

    @Test
    fun `szunetelo orzonel es navigacios sav nelkul nincs csik`() {
        val ki = GuardPolicy.strips(active = false, callPhase = CallPhase.IDLE, hasNavigationBar = true)
        assertFalse(ki.top || ki.bottom)
        val gombos = GuardPolicy.strips(active = true, callPhase = CallPhase.IDLE, hasNavigationBar = false)
        assertFalse(gombos.bottom)
    }

    @Test
    fun `feherlistas app elol a nagy haza-sav jon a halott csik helyett`() {
        val s = GuardPolicy.strips(active = true, callPhase = CallPhase.IDLE, hasNavigationBar = true, foreignAppInFront = true)
        assertTrue("az ertesitesi sav lehuzhato lett", s.top)
        assertTrue("nincs haza-sav", s.homeBar)
        assertFalse("a halott csik a haza-sav ala kerulne", s.bottom)
    }

    @Test
    fun `a haza-sav fizikai gombos keszuleken is kint van`() {
        val s = GuardPolicy.strips(active = true, callPhase = CallPhase.IDLE, hasNavigationBar = false, foreignAppInFront = true)
        assertTrue(s.homeBar)
    }

    @Test
    fun `hivas alatt es admin modban nincs haza-sav`() {
        for (fazis in listOf(CallPhase.RINGING, CallPhase.DIALING, CallPhase.ACTIVE)) {
            assertFalse(GuardPolicy.strips(true, fazis, true, foreignAppInFront = true).homeBar)
        }
        assertFalse(GuardPolicy.strips(false, CallPhase.IDLE, true, foreignAppInFront = true).homeBar)
    }

    @Test
    fun `az idegen app jelzot csak Activity-valtas billenti at`() {
        val own = "hu.steintyqsou.grannylauncher"
        val wl = setOf("com.whatsapp")
        fun f(prev: Boolean, pkg: String, act: Boolean) =
            GuardPolicy.foreignAppInFront(prev, own, wl, pkg, act)

        assertTrue(f(false, "com.whatsapp", true))
        // A billentyuzet vagy egy parbeszedablak nem viszi el a haza-savot.
        assertTrue(f(true, "com.google.android.inputmethod.latin", false))
        assertTrue(f(true, GuardPolicy.SYSTEM_UI, false))
        // Hazaertunk.
        assertFalse(f(true, own, true))
        // A telefonos rendszercsomag a launcher hivaskepernyoje mogott fut: nem idegen app.
        assertFalse(f(false, "com.android.server.telecom", true))
    }

    @Test
    fun `a hangero es a vissza gomb soha nincs elnyelve`() {
        // KEYCODE_VOLUME_UP=24, VOLUME_DOWN=25: a rejtett admin-belepo.
        // KEYCODE_BACK=4: a launcher maga kezeli (BackPolicy).
        for (kod in listOf(24, 25, 4)) {
            assertFalse("elnyelt gomb: $kod", GuardPolicy.blocksKey(true, kod))
        }
        assertTrue(GuardPolicy.blocksKey(true, 187)) // APP_SWITCH
        assertFalse(GuardPolicy.blocksKey(false, 187))
    }
}
