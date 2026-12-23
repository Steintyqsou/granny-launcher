package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A fehérlista. A néma hiba: egy engedélyezett Beállítások vagy egy másik
 * kezdőképernyő — a zár ott van, csak épp kinyitható.
 */
class AppWhitelistTest {

    private val own = "hu.steintyqsou.grannylauncher"

    @Test
    fun `a beallitasok es a rendszerfelulet sosem engedelyezheto`() {
        for (pkg in listOf("com.android.settings", "com.android.systemui", "com.android.packageinstaller")) {
            assertFalse(pkg, AppWhitelist.canAllow(pkg, own, isHomeApp = false))
        }
    }

    @Test
    fun `masik kezdokepernyo nem engedelyezheto`() {
        assertFalse(AppWhitelist.canAllow("com.android.launcher3", own, isHomeApp = true))
    }

    @Test
    fun `a sajat csomag es az ures nev nem kerul a listara`() {
        assertFalse(AppWhitelist.canAllow(own, own, isHomeApp = false))
        assertFalse(AppWhitelist.canAllow("", own, isHomeApp = false))
    }

    @Test
    fun `egy sima app engedelyezheto`() {
        assertTrue(AppWhitelist.canAllow("com.whatsapp", own, isHomeApp = false))
    }

    @Test
    fun `a regi mentesben bent maradt tiltott csomag kiszurodik`() {
        val allowed = AppWhitelist.userAllowed(
            homeApps = setOf("com.whatsapp", "com.android.settings"),
            extra = setOf("org.telegram", own, ""),
            ownPackage = own,
        )
        assertEquals(setOf("com.whatsapp", "org.telegram"), allowed)
    }

    @Test
    fun `az orzo a rendszer csomagjai mellett a feherlistat is engedi`() {
        val all = LockPolicy.allowedPackages(own, AppWhitelist.userAllowed(setOf("com.whatsapp"), emptySet(), own))
        assertTrue("com.whatsapp" in all)
        assertTrue(own in all)
        assertTrue("com.android.server.telecom" in all)
        assertFalse("com.android.settings" in all)
    }
}
