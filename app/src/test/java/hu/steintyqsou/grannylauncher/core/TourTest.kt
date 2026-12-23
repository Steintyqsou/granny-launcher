package hu.steintyqsou.grannylauncher.core

import hu.steintyqsou.grannylauncher.core.Tour.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TourTest {

    @Test
    fun `az oraval kezd - a kilepes modjaval -, es a kezdolapon zarul`() {
        assertEquals(Step.HOME_CLOCK, Tour.STEPS.first())
        assertEquals(Tour.Target.CLOCK, Tour.STEPS.first().target)
        assertEquals("HOME", Tour.STEPS.last().screen)
        assertTrue(Tour.isLast(Tour.STEPS.last()))
    }

    @Test
    fun `sorrend - telefon, aztan uzenetek, aztan vaku es kamera`() {
        val kepernyok = Tour.STEPS.map { it.screen }
        val telefon = kepernyok.indexOf("PHONE")
        val uzenetek = kepernyok.indexOf("MESSAGES")
        val kamera = kepernyok.indexOf("CAMERA")
        assertTrue(telefon in 0 until uzenetek)
        assertTrue(uzenetek < kamera)
    }

    @Test
    fun `a telefon minden menupontja sorra kerul`() {
        val celok = Tour.STEPS.filter { it.screen == "PHONE" }.map { it.target }.toSet()
        assertTrue(celok.containsAll(setOf(
            Tour.Target.FAVORITES, Tour.Target.ALL_CONTACTS, Tour.Target.CALL_LOG, Tour.Target.DIAL,
        )))
    }

    @Test
    fun `a fogaskerekkel er veget, gondozoi modban, es barmikor bezarhato`() {
        val utolso = Tour.STEPS.last()
        assertEquals(Step.SETTINGS_GEAR, utolso)
        assertEquals(Tour.Target.GEAR, utolso.target)
        assertTrue(utolso.needsAdmin && utolso.tryIt && utolso.advanceOnTap)
        // A vaku/kamera kerdes elotte jon, es nem a vege.
        assertEquals(Step.KEEP_TRIAL, Tour.STEPS[Tour.STEPS.size - 2])
        assertTrue(Tour.CLOSABLE)
    }

    @Test
    fun `a kamera gomb koppintasra tovabblep - a vakunal a Tovabb kell`() {
        // A hiba: a kamera megnyilt, a bemutato a kezdolapon ragadt.
        assertTrue(Step.HOME_CAMERA.advanceOnTap)
        assertEquals("CAMERA", Tour.next(Step.HOME_CAMERA)?.screen)
        assertTrue(!Step.HOME_FLASH.advanceOnTap)
        // Csak kiprobalhato lepes lephet koppintasra.
        assertTrue(Tour.STEPS.filter { it.advanceOnTap }.all { it.tryIt })
    }

    @Test
    fun `a vegen a tippek - tok, tolto, gyorshivo linkkel - a zaras elott`() {
        val tippek = listOf(Step.TIP_CASE, Step.TIP_CHARGER, Step.TIP_SPEED_DIAL)
        assertEquals(tippek, Tour.STEPS.dropLast(2).takeLast(3))
        assertEquals(listOf(Step.TIP_SPEED_DIAL), Tour.STEPS.filter { it.showsLink })
        assertTrue(Links.SPEED_DIAL_INFO.startsWith("https://"))
    }

    @Test
    fun `csak a vaku, a kamera, az exponalo es a zaro fogaskerek nyomhato`() {
        val kiprobalhato = Tour.STEPS.filter { it.tryIt }.map { it.target }.toSet()
        assertEquals(
            setOf(Tour.Target.FLASH, Tour.Target.CAMERA, Tour.Target.SHUTTER, Tour.Target.GEAR),
            kiprobalhato,
        )
        // A vakuhoz, kamerahoz es exponalohoz azok be vannak kapcsolva.
        assertTrue(Tour.STEPS.filter { it.tryIt && it.target != Tour.Target.GEAR }.all { it.needsTrial })
    }
}
