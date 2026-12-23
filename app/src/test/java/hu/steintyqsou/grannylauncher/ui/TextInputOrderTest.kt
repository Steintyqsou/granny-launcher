package hu.steintyqsou.grannylauncher.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A láncolt bevitel (SOS: szám → név) sorrendje.
 *
 * A néma hiba: a „Kész" előbb adta le az eredményt — ami szinkron megnyitotta
 * a név-képernyőt —, és csak UTÁNA zárta le „ami épp fent van". A két
 * tranzakció egy kötegben futott, és a név helyett a számos billentyűzet
 * maradt kint.
 */
class TextInputOrderTest {

    private fun forras(relativ: String): String {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            for (jelolt in listOf(File(dir, relativ), File(dir, "app/$relativ"))) {
                if (jelolt.isFile) return jelolt.readText()
            }
            dir = dir.parentFile
        }
        throw AssertionError("nem talalom: $relativ")
    }

    @Test
    fun `a Kesz elobb a SAJAT atfedeset zarja, utana ad eredmenyt`() {
        val kod = forras("src/main/java/hu/steintyqsou/grannylauncher/ui/TextInputFragment.kt")
        val kezdet = kod.indexOf("binding.done.onPress")
        assertTrue("nincs Kesz gomb", kezdet >= 0)
        val blokk = kod.substring(kezdet, kod.indexOf("\n        }", kezdet))

        val bezaras = blokk.indexOf("host.dismissOverlay(this)")
        val eredmeny = blokk.indexOf("setFragmentResult(")
        assertTrue("a Kesz nem a sajat fragmentjet zarja:\n$blokk", bezaras >= 0)
        assertTrue("nincs eredmeny:\n$blokk", eredmeny >= 0)
        assertTrue("az eredmeny megint a bezaras ELOTT van:\n$blokk", bezaras < eredmeny)
    }
}
