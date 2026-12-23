package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomePickerTest {

    private val sajat = "hu.steintyqsou.grannylauncher"

    @Test
    fun `a gyari launchert valasztja`() {
        val jeloltek = listOf(sajat, "com.android.launcher3", "com.valami.masik")
        assertEquals("com.android.launcher3", HomePicker.pick(jeloltek, sajat))
    }

    @Test
    fun `sosem valasztja onmagat`() {
        // Magunkat inditva semmi nem tortenne, es a gomb rossznak latszana.
        assertNull(HomePicker.pick(listOf(sajat), sajat))
        assertEquals("com.valami.masik", HomePicker.pick(listOf(sajat, "com.valami.masik"), sajat))
    }

    @Test
    fun `a rendszer valasztojat nem veszi launchernek`() {
        // Az "android" es a beallitasok is kezdokepernyokent hirdetik magukat,
        // de oda kilepni nem lenne kilepes.
        for (hamis in listOf("android", "com.android.settings", "com.android.systemui")) {
            assertNull("ezt nem szabad valasztania: $hamis", HomePicker.pick(listOf(hamis), sajat))
        }
        assertEquals(
            "com.android.launcher3",
            HomePicker.pick(listOf("android", "com.android.launcher3"), sajat),
        )
    }

    @Test
    fun `ismeretlen launchert is elfogad, ha nincs mas`() {
        assertEquals("hu.valaki.launcher", HomePicker.pick(listOf("hu.valaki.launcher"), sajat))
    }

    @Test
    fun `nincs mit valasztani`() {
        assertNull(HomePicker.pick(emptyList(), sajat))
        assertNull(HomePicker.pick(listOf("", "   "), sajat))
    }

    @Test
    fun `az ismetlodes nem zavarja meg`() {
        val jeloltek = listOf("com.android.launcher3", "com.android.launcher3", sajat)
        assertEquals("com.android.launcher3", HomePicker.pick(jeloltek, sajat))
    }

    @Test
    fun `a sorrend szamit, nem a talalas sorrendje`() {
        // Ha egy ismeretlen launcher elorebb all a listaban, akkor is a gyari nyer.
        val jeloltek = listOf("hu.valaki.launcher", "com.android.launcher3")
        assertEquals("com.android.launcher3", HomePicker.pick(jeloltek, sajat))
    }
}
