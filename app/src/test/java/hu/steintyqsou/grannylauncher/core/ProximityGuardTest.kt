package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProximityGuardTest {

    @Test
    fun `binaris erzekelo - letakarva nulla, szabadon a maximum`() {
        // A legtobb telefon erzekeloje csak ket erteket ad.
        assertTrue(ProximityGuard.isCovered(value = 0f, maxRange = 5f))
        assertFalse(ProximityGuard.isCovered(value = 5f, maxRange = 5f))
    }

    @Test
    fun `egesz kicsi maximummal is mukodik`() {
        // Van, ahol a maximum 1 cm. Fix 5 cm-es kuszobbel a "szabad" allapot is
        // takarasnak latszana, es a kepernyo SOHA nem fogadna erintest.
        assertTrue(ProximityGuard.isCovered(0f, maxRange = 1f))
        assertFalse(ProximityGuard.isCovered(1f, maxRange = 1f))
    }

    @Test
    fun `tavolsagot mero erzekelonel 5 cm a hatar`() {
        assertTrue(ProximityGuard.isCovered(2f, maxRange = 100f))
        assertFalse(ProximityGuard.isCovered(8f, maxRange = 100f))
        // Pont a hataron mar nem takaras.
        assertFalse(ProximityGuard.isCovered(5f, maxRange = 100f))
    }

    @Test
    fun `hibas meres NEM tilt`() {
        // Ez a legfontosabb sor. Egy rossz erzekelo (-1, NaN, 0 maximum) mellett
        // a "biztonsagos" valasz az lenne, hogy tiltunk - es akkor a telefon
        // kepernyoje halott marad, minden magyarazat nelkul. Inkabb engedunk.
        assertFalse(ProximityGuard.isCovered(-1f, maxRange = 5f))
        assertFalse(ProximityGuard.isCovered(Float.NaN, maxRange = 5f))
        assertFalse(ProximityGuard.isCovered(0f, maxRange = 0f))
        assertFalse(ProximityGuard.isCovered(0f, maxRange = -5f))
        assertFalse(ProximityGuard.isCovered(0f, maxRange = Float.NaN))
    }

    @Test
    fun `kikapcsolt vedelem soha nem tilt`() {
        assertFalse(ProximityGuard.blocksTouch(enabled = false, covered = true))
        assertFalse(ProximityGuard.blocksTouch(enabled = false, covered = false))
    }

    @Test
    fun `bekapcsolva csak takaraskor tilt`() {
        assertTrue(ProximityGuard.blocksTouch(enabled = true, covered = true))
        assertFalse(ProximityGuard.blocksTouch(enabled = true, covered = false))
    }

    @Test
    fun `hibas maximum mellett a LATOTT legnagyobb ertek dont`() {
        // Ez volt a nema hiba: van driver, ami 0-t mond maximumkent. A vedelem
        // ilyenkor bekapcsolva allt, az erzekelo be volt kotve, esemenyek is
        // jottek - es a kepernyo megis reagalt mindenre.
        assertFalse("meg semmit nem lattunk", ProximityGuard.isCovered(0f, maxRange = 0f))
        assertTrue(
            "a korabban latott 8 cm-bol tudjuk, hogy a 0 takaras",
            ProximityGuard.isCovered(0f, maxRange = 0f, farthestSeen = 8f),
        )
    }

    @Test
    fun `a figyelo megtanulja a szabad erteket`() {
        val figyelo = ProximityGuard.Watcher()
        // Hibas maximumot ad az erzekelo, es takarassal indulunk: inkabb nem
        // tiltunk, mint hogy a telefon halott kepernyovel jojjon fel.
        figyelo.onReading(0f, maxRange = 0f)
        assertFalse(figyelo.covered)

        // Elveszik a kezbol: ez a "szabad" ertek.
        figyelo.onReading(8f, maxRange = 0f)
        assertFalse(figyelo.covered)

        // Innentol a takaras felismerheto.
        assertTrue(figyelo.onReading(0f, maxRange = 0f))
        assertTrue(figyelo.covered)
    }

    @Test
    fun `a figyelo csak valtozaskor jelez`() {
        val figyelo = ProximityGuard.Watcher()
        figyelo.onReading(8f, 8f)
        assertTrue("az elso takaras valtozas", figyelo.onReading(0f, 8f))
        assertFalse("a masodik ugyanolyan meres mar nem", figyelo.onReading(0f, 8f))
        assertTrue("a felszabadulas megint valtozas", figyelo.onReading(8f, 8f))
    }

    @Test
    fun `a hibas meres nem billenti at az allapotot`() {
        val figyelo = ProximityGuard.Watcher()
        figyelo.onReading(8f, 8f)
        figyelo.onReading(0f, 8f)
        assertTrue(figyelo.covered)
        figyelo.onReading(Float.NaN, 8f)
        assertTrue("egy hibas meres eltuntette a takarast", figyelo.covered)
    }

    @Test
    fun `a leiratkozas elengedi a takarast`() {
        val figyelo = ProximityGuard.Watcher()
        figyelo.onReading(8f, 8f)
        figyelo.onReading(0f, 8f)
        assertTrue(figyelo.covered)
        figyelo.release()
        assertFalse(figyelo.covered)
    }
}
