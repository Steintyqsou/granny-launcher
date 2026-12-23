package hu.steintyqsou.grannylauncher.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A nem fogadott hívás tartozás — a BEKÖTÉS őrzése.
 *
 * A törölt sor kényelmesnek látszik, és bármikor visszacsúszhat: „nyilván látta,
 * hiszen megnyitotta a listát". Csakhogy pont ez volt a hiba — a napló
 * megnyitása egyszerre mindenkit elintézettnek jelölt, és aki nem lett
 * visszahívva, arról többé semmi nem szólt.
 */
class CallLogWiringTest {

    private fun forras(nev: String): String {
        val relativ = "src/main/java/hu/steintyqsou/grannylauncher/ui/$nev"
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            for (jelolt in listOf(File(dir, relativ), File(dir, "app/$relativ"))) {
                if (jelolt.isFile) return jelolt.readText()
            }
            dir = dir.parentFile
        }
        throw AssertionError("nem talalom: $nev")
    }

    private fun metodus(kod: String, fej: String): String {
        val kezdet = kod.indexOf(fej)
        assertTrue("nincs ilyen metodus: $fej", kezdet >= 0)
        return kod.substring(kezdet, kod.indexOf("\n    }", kezdet))
    }

    @Test
    fun `a naplo megnyitasa nem intez el semmit`() {
        val test = metodus(forras("PhoneFragment.kt"), "private fun showCallLog()")
        assertTrue(
            "a naplo megnyitasa elintezettnek jelol hivasokat:\n$test",
            !test.contains("markMissedSeen"),
        )
    }

    @Test
    fun `a tarcsazas onmagaban nem intez el semmit`() {
        // A regi kod itt hivta a markMissedSeen-t: mar a tarcsazas eltuntette a
        // piros pottyot, meg mielott barki felvette volna.
        val test = metodus(forras("PhoneFragment.kt"), "private fun call(name: String, number: String)")
        assertTrue(
            "a tarcsazas azonnal elintezettnek jelol:\n$test",
            !test.contains("markMissedSeen"),
        )
        assertTrue(
            "a tarcsazas nem a kozponti uton megy:\n$test",
            test.contains("startOutgoingCall("),
        )

        // A visszahivas megjegyzese ott van, ahol a hivas TENYLEG elindul -
        // kulonben egy lefujt visszaszamlalas utan a kovetkezo hivas tuntetne
        // el valaki mas nem fogadott hivasat.
        val hely = metodus(forras("MainActivity.kt"), "fun placeCallNow(number: String)")
        assertTrue("a tenyleges tarcsazas nem jegyzi meg a visszahivast:\n$hely", hely.contains("noteCallback("))
    }

    @Test
    fun `a hivasfigyelo szol a letrejott vonalrol`() {
        // Enelkul a visszahivas SOHA nem rendezne a tartozast: a piros potty
        // orokre ott maradna, es a nagyi ujra meg ujra visszahivna.
        val kod = forras("MainActivity.kt")
        val kezdet = kod.indexOf("private val callListener")
        assertTrue("nincs hivasfigyelo", kezdet >= 0)
        val test = kod.substring(kezdet, kod.indexOf("\n    }", kezdet))
        assertTrue("a hivasfigyelo nem szol a ViewModelnek:\n$test", test.contains("onCallPhase("))
    }
}
