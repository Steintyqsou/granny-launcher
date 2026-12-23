package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomPanTest {

    private val eps = 0.001f

    @Test
    fun `a csuszka ket vege 1x es 5x`() {
        assertEquals(1f, ZoomPan.zoomFromProgress(0, 100), eps)
        assertEquals(5f, ZoomPan.zoomFromProgress(100, 100), eps)
        assertEquals(3f, ZoomPan.zoomFromProgress(50, 100), eps)
        // Hatarontuli ertek es nulla maximum sem ad ertelmetlen nagyitast.
        assertEquals(5f, ZoomPan.zoomFromProgress(500, 100), eps)
        assertEquals(1f, ZoomPan.zoomFromProgress(30, 0), eps)
    }

    @Test
    fun `nagyitas nelkul a kep kozepen all, es nem huzhato`() {
        // 1000x500-as nezet, 400x400-as kep: 500-ra nagyitva, kozepen.
        val p = ZoomPan.place(1000f, 500f, 400f, 400f, 1f, 0f, 0f)
        assertEquals(1.25f, p.scale, eps)
        assertEquals(500f, p.centerX, eps)
        assertEquals(250f, p.centerY, eps)
        assertEquals(0f to 0f, ZoomPan.clampPan(1000f, 500f, 400f, 400f, 1f, 300f, -300f))
    }

    @Test
    fun `nagyitva csak addig huzhato, amig a kep szele ki nem er`() {
        // 2x: a kep 1000x1000, a nezet 1000x500 -> fuggolegesen 250-et lehet tolni.
        val (x, y) = ZoomPan.clampPan(1000f, 500f, 400f, 400f, 2f, 999f, -999f)
        assertEquals(0f, x, eps)
        assertEquals(-250f, y, eps)
        val p = ZoomPan.place(1000f, 500f, 400f, 400f, 2f, x, y)
        // A kep alja pont a nezet aljan van, nem feljebb.
        assertEquals(500f, p.centerY + 200f * p.scale, eps)
    }

    @Test
    fun `fektetett telefonon a fekvo video kitolti az allo kepernyo hosszat`() {
        // Allo nezet 400x800, fekvo video 1600x900.
        val alap = ZoomPan.fitScale(400f, 800f, 1600f, 900f, rotation = 0)
        val forditva = ZoomPan.fitScale(400f, 800f, 1600f, 900f, rotation = 270)
        assertEquals(0.25f, alap, eps)          // allva: 400x225-os csik
        assertEquals(400f / 900f, forditva, eps) // elforditva: 400x711, majdnem kétszer akkora
        // Elforgatva a vizszintes huzas a video "magassagan" mulik: 2x-en
        // 800 szeles, tehat 200-at lehet oldalra tolni.
        val (x, _) = ZoomPan.clampPan(400f, 800f, 1600f, 900f, 2f, 500f, 0f, rotation = 270)
        assertEquals(200f, x, eps)
    }

    @Test
    fun `nagyitaskor az eltolas aranyosan no, kicsinyiteskor visszahuzodik`() {
        assertEquals(200f, ZoomPan.rescalePan(100f, 2f, 4f), eps)
        assertEquals(50f, ZoomPan.rescalePan(100f, 2f, 1f), eps)
        assertEquals(0f, ZoomPan.rescalePan(100f, 0f, 2f), eps)
    }

    @Test
    fun `meg nem ismert tartalommeretnel nem oszt nullaval`() {
        val p = ZoomPan.place(100f, 100f, 0f, 0f, 2f, 0f, 0f)
        assertEquals(2f, p.scale, eps)
    }
}
