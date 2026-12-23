package hu.steintyqsou.grannylauncher.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A NÉMA hiba, ami ellen ez a teszt van: a `HomeIntentPolicy` meg volt írva,
 * le volt tesztelve, sőt a `MainActivity` importálta is — csak éppen SOHA nem
 * hívta meg. Az `onNewIntent` feltétel nélkül hazalépett, és mivel csengéskor
 * a saját `LauncherInCallService`-ünk indítja újra az Activityt, a bejövő hívás
 * képernyője azonnal eltűnt: a hívást nem lehetett fogadni.
 *
 * Egy döntést mérő egységteszt ezt nem fogja meg — a döntés helyes volt. Csak a
 * BEKÖTÉS hiányzott, ezért itt a forrást magát mérjük.
 */
class NewIntentWiringTest {

    private fun mainActivitySource(): String {
        val relativ = "src/main/java/hu/steintyqsou/grannylauncher/ui/MainActivity.kt"
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            for (jelolt in listOf(File(dir, relativ), File(dir, "app/$relativ"))) {
                if (jelolt.isFile) return jelolt.readText()
            }
            dir = dir.parentFile
        }
        throw AssertionError("nem talalom a MainActivity.kt-t innen: ${File("").absolutePath}")
    }

    private fun onNewIntentBody(source: String): String {
        val kezdet = source.indexOf("override fun onNewIntent(")
        assertTrue("nincs onNewIntent a MainActivity-ben", kezdet >= 0)
        // A metódus a saját behúzási szintjén záródik: a következő "\n    }" sor.
        val veg = source.indexOf("\n    }", kezdet)
        assertTrue("nem zarodik az onNewIntent", veg > kezdet)
        return source.substring(kezdet, veg)
    }

    @Test
    fun `az onNewIntent megkerdezi a HomeIntentPolicy-t`() {
        val body = onNewIntentBody(mainActivitySource())
        assertTrue(
            "az onNewIntent nem hivja a HomeIntentPolicy.shouldGoHome-ot:\n$body",
            body.contains("HomeIntentPolicy.shouldGoHome("),
        )
    }

    @Test
    fun `a hazalepes a dontes UTAN tortenik`() {
        val body = onNewIntentBody(mainActivitySource())
        val dontes = body.indexOf("HomeIntentPolicy.shouldGoHome(")
        val haza = body.indexOf("show(Screen.HOME)")
        assertTrue("nincs hazalepes az onNewIntentben", haza >= 0)
        assertTrue(
            "az onNewIntent a dontes ELOTT lep haza - pont ez volt a hiba:\n$body",
            dontes in 0 until haza,
        )
    }

    @Test
    fun `a HOME gomb nem oldja fel a zarkepernyot`() {
        // A `dismissOverlay()` a zárfragmentet is leszedné: HOME-mal ki lehetne
        // sétálni a zárból. A vissza-gomb ugyanezt már kivédi.
        val body = onNewIntentBody(mainActivitySource())
        if (!body.contains("dismissOverlay()")) return
        assertTrue(
            "az onNewIntent feltetel nelkul szedi le az atfedest - a zar is elmegy:\n$body",
            body.contains("LOCK_TAG"),
        )
    }
}
