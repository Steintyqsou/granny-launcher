package hu.steintyqsou.grannylauncher.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A véletlen érintés elleni védelem BEKÖTÉSE.
 *
 * A tiltásnak a `dispatchTouchEvent`-ben kell lennie, mert az a legfelső pont:
 * minden gomb, fragment és átfedés alatta van. Bárhol máshol (egy-egy gombon,
 * egy fragmentben) az első olyan képernyő kimaradna, amire senki nem gondolt —
 * és pont az engedné át a zsebben induló hívást.
 */
class TouchGuardWiringTest {

    private fun mainActivity(): String {
        val relativ = "src/main/java/hu/steintyqsou/grannylauncher/ui/MainActivity.kt"
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            for (jelolt in listOf(File(dir, relativ), File(dir, "app/$relativ"))) {
                if (jelolt.isFile) return jelolt.readText()
            }
            dir = dir.parentFile
        }
        throw AssertionError("nem talalom a MainActivity.kt-t")
    }

    @Test
    fun `az erintes a legfelso ponton szurodik`() {
        val kod = mainActivity()
        val kezdet = kod.indexOf("override fun dispatchTouchEvent(")
        assertTrue("nincs dispatchTouchEvent a MainActivity-ben", kezdet >= 0)
        val test = kod.substring(kezdet, kod.indexOf("\n    }", kezdet))
        assertTrue(
            "a dispatchTouchEvent nem kerdezi meg a ProximityGuard-ot:\n$test",
            test.contains("ProximityGuard.blocksTouch("),
        )
    }

    @Test
    fun `a hardveres gombok nem szurodnek`() {
        // Ha az erzekelo beragadna, a hangero-paros admin-belepo az egyetlen
        // kijarat. Egy dispatchKeyEvent-es tiltas ezt is elvenne.
        val kod = mainActivity()
        assertTrue(
            "a billentyuk is szurve vannak - beragadt erzekelonel nincs kijarat",
            !kod.contains("override fun dispatchKeyEvent("),
        )
    }

    @Test
    fun `a vedelem lekapcsolasa elengedi a takaras allapotat`() {
        // Nema hiba: a leiratkozas utan bennragadt "letakarva" ertek a vedelem
        // ujra bekapcsolasakor azonnal halott kepernyot adna, erzekelo-esemeny
        // nelkul.
        val kod = mainActivity()
        val kezdet = kod.indexOf("private fun syncProximity()")
        assertTrue("nincs syncProximity", kezdet >= 0)
        val test = kod.substring(kezdet, kod.indexOf("\n    }", kezdet))
        assertTrue(
            "a leiratkozas nem engedi el a takaras allapotat:\n$test",
            test.contains(".release()"),
        )
    }
}
