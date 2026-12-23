package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockSequenceTest {

    private fun nyom(vararg sarkok: LockCorner): LockSequence.State =
        sarkok.fold(LockSequence.State()) { allapot, sarok -> LockSequence.press(allapot, sarok) }

    @Test
    fun `a helyes sorrend kinyitja`() {
        val vegallapot = nyom(
            LockCorner.BOTTOM_LEFT,
            LockCorner.BOTTOM_RIGHT,
            LockCorner.TOP_RIGHT,
        )
        assertTrue(vegallapot.unlocked)
    }

    @Test
    fun `a szamok 1-tol indulnak`() {
        // 0-tol szamozva a bal also sarokban "0" allna - a nagyi nem tudna,
        // hogy azzal kell kezdeni.
        assertEquals(1, LockSequence.labelOf(LockCorner.BOTTOM_LEFT))
        assertEquals(2, LockSequence.labelOf(LockCorner.BOTTOM_RIGHT))
        assertEquals(3, LockSequence.labelOf(LockCorner.TOP_RIGHT))
    }

    @Test
    fun `a megnyomott sarok eltunik`() {
        val egy = nyom(LockCorner.BOTTOM_LEFT)
        assertFalse(egy.isVisible(LockCorner.BOTTOM_LEFT))
        assertTrue(egy.isVisible(LockCorner.BOTTOM_RIGHT))
        assertTrue(egy.isVisible(LockCorner.TOP_RIGHT))
        assertEquals(listOf(LockCorner.BOTTOM_RIGHT, LockCorner.TOP_RIGHT), egy.visible)
    }

    @Test
    fun `rossz sarokra VISSZAALL az elejere`() {
        // Ez a lenyeg. Ha a rossz nyomas csak "nem csinal semmit", eleg lenne a
        // harom sarkot korbenyomkodni, es a zar elobb-utobb kinyilna.
        val allapot = nyom(LockCorner.BOTTOM_LEFT, LockCorner.TOP_RIGHT)
        assertEquals(0, allapot.step)
        assertEquals(LockSequence.ORDER, allapot.visible)
        assertFalse(allapot.unlocked)
    }

    @Test
    fun `rossz kezdessel sem nyilik`() {
        assertFalse(nyom(LockCorner.TOP_RIGHT).unlocked)
        assertFalse(nyom(LockCorner.BOTTOM_RIGHT).unlocked)
        assertEquals(0, nyom(LockCorner.TOP_RIGHT).step)
    }

    @Test
    fun `korbenyomkodva sem nyilik ki veletlenul`() {
        // Minden sarkot sorban, tobbszor: egyszer sem szabad kinyilnia.
        var allapot = LockSequence.State()
        repeat(20) {
            for (sarok in listOf(LockCorner.TOP_RIGHT, LockCorner.BOTTOM_RIGHT)) {
                allapot = LockSequence.press(allapot, sarok)
                assertFalse("kinyilt rossz sorrendbol", allapot.unlocked)
            }
        }
    }

    @Test
    fun `mar eltunt sarok ujranyomasa nem visz vissza`() {
        // Elkesett erintes a mar eltunt sarkon nem ronthatja el a haladast.
        val ketto = nyom(LockCorner.BOTTOM_LEFT, LockCorner.BOTTOM_RIGHT)
        assertEquals(2, ketto.step)
        val ujra = LockSequence.press(ketto, LockCorner.BOTTOM_LEFT)
        assertEquals(2, ujra.step)
        assertTrue(LockSequence.press(ujra, LockCorner.TOP_RIGHT).unlocked)
    }

    @Test
    fun `kinyitas utan mar nem valtozik`() {
        val nyitva = nyom(LockCorner.BOTTOM_LEFT, LockCorner.BOTTOM_RIGHT, LockCorner.TOP_RIGHT)
        for (sarok in LockCorner.values()) {
            assertTrue(LockSequence.press(nyitva, sarok).unlocked)
        }
        assertTrue(nyitva.visible.isEmpty())
    }

    @Test
    fun `harom sarok van, egyszer mindegyik`() {
        assertEquals(3, LockSequence.ORDER.size)
        assertEquals(LockSequence.ORDER.size, LockSequence.ORDER.toSet().size)
        assertEquals(LockCorner.values().toSet(), LockSequence.ORDER.toSet())
    }
}
