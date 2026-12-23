package hu.steintyqsou.grannylauncher.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Az elalvás utáni kezdőlap BEKÖTÉSE.
 *
 * Ugyanaz a néma hiba fenyeget, ami az `onNewIntent`-nél már megtörtént egyszer:
 * a szabály meg van írva és le van tesztelve, csak épp senki nem hívja meg. A
 * hiányt kézzel is nehéz észrevenni — a telefon a legtöbbször úgyis a
 * kezdőlapon áll, amikor elalszik.
 */
class SleepWiringTest {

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
    fun `a kepernyo elalvasa megkerdezi a szabalyt`() {
        val kod = mainActivity()
        // A "->" kell: az `IntentFilter`-ben is szerepel ugyanez a nev, es az
        // elso talalat oda vinne - a teszt pedig ures szoveget vizsgalna.
        val kezdet = kod.indexOf("Intent.ACTION_SCREEN_OFF ->")
        assertTrue("nincs kepernyo-elalvas AG a figyeloben", kezdet >= 0)
        val ag = kod.substring(kezdet, kod.indexOf("Intent.ACTION_SCREEN_ON ->", kezdet))
        assertTrue(
            "az elalvas nem hivja a HomeIntentPolicy.shouldGoHomeAfterSleep-et:\n$ag",
            ag.contains("HomeIntentPolicy.shouldGoHomeAfterSleep("),
        )
    }

    @Test
    fun `az ebredes potolja az elmaradt kezdolapot`() {
        // Elalvaskor az Activity mar allhat: a fragment-csere ilyenkor kivetelt
        // dobna. Ha az onStart nem probalja ujra, a kezdolap NEMAN elmarad.
        val kod = mainActivity()
        val onStart = kod.substring(kod.indexOf("override fun onStart()"))
            .substringBefore("\n    override fun onStop()")
        assertTrue(
            "az onStart nem potolja az elmaradt kezdolapra allast:\n$onStart",
            onStart.contains("applyPendingHome()"),
        )
    }
}
