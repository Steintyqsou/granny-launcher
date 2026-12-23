package hu.steintyqsou.grannylauncher.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A védett mód zár indulásának BEKÖTÉSE.
 *
 * A néma hiba, ami ezt kikényszerítette: a zár egy mentett kapcsolótól függött,
 * a kapcsoló pedig `false`-ra állt — és onnantól a telefon minden indulásnál
 * zár nélkül jött fel. Semmi nem jelezte; a kezdőlap ugyanúgy nézett ki. Csak
 * akkor derült ki, amikor már oda volt adva.
 */
class LockStartWiringTest {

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

    private fun onStart(): String {
        val kod = mainActivity()
        val kezdet = kod.indexOf("override fun onStart()")
        assertTrue("nincs onStart", kezdet >= 0)
        return kod.substring(kezdet, kod.indexOf("\n    override fun onStop()", kezdet))
    }

    @Test
    fun `az indulas a szabalyt kerdezi, nem a mentett kapcsolot`() {
        val test = onStart()
        assertTrue(
            "az onStart nem hivja a LockPolicy.shouldLockOnStart-ot:\n$test",
            test.contains("LockPolicy.shouldLockOnStart("),
        )
        assertTrue("az onStart nem indit védett módot:\n$test", test.contains("engageLock("))
    }

    @Test
    fun `a zar nem fugg a mentett kapcsolo IGAZ erteketol`() {
        // A regi alak: `if (preferences.read().lockEnabled && ...)`. Ha ez
        // visszakerul, a kapcsolo megint kizarhatja a zarat.
        val test = onStart()
        assertTrue(
            "az indulas megint a mentett kapcsolotol fugg:\n$test",
            !test.contains("preferences.read().lockEnabled &&"),
        )
    }
}
