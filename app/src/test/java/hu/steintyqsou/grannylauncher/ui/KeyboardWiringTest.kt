package hu.steintyqsou.grannylauncher.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Alapból a saját billentyűzet ír, nem a rendszeré.
 *
 * Egy új `EditText` némán a rendszer apró billentyűzetét hozná elő, és a hosszú
 * gombnyomás mód sem védene tőle. Ezért minden szövegmezőt ki kell némítani a
 * kódban, a beírás pedig a saját [KeyboardView]-n megy.
 *
 * EGY kivétel van: a szövegbevitel külső-billentyűzetes mezője, ami pont a
 * rendszer billentyűzetének való (Kezelés → Külső billentyűzet, a kínai,
 * japán nyelv, és a technikai beállítások: token, jelszó). Ennél a mezőnél azt
 * mérjük, hogy CSAK a választás után kerül elő.
 */
class KeyboardWiringTest {

    /** Szándékosan a rendszer billentyűzetére váró mezők: layout-azonosító → forrásfájl. */
    private val systemKeyboardFields = mapOf("system_input" to "TextInputFragment.kt")

    private fun projektGyoker(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            for (jelolt in listOf(File(dir, "src/main"), File(dir, "app/src/main"))) {
                if (jelolt.isDirectory) return jelolt
            }
            dir = dir.parentFile
        }
        throw AssertionError("nem talalom a forrasokat innen: ${File("").absolutePath}")
    }

    private fun forrasok(): String {
        val ui = File(projektGyoker(), "java/hu/steintyqsou/grannylauncher/ui")
        return ui.walkTopDown().filter { it.extension == "kt" }
            .joinToString("\n") { it.readText() }
    }

    private fun layoutok(): List<File> =
        File(projektGyoker(), "res/layout").listFiles()?.filter { it.extension == "xml" }.orEmpty()

    /** `reply_text` -> `replyText`, ahogy a view binding nevezi. */
    private fun camel(id: String): String =
        id.split("_").mapIndexed { i, resz ->
            if (i == 0) resz else resz.replaceFirstChar { it.uppercase() }
        }.joinToString("")

    @Test
    fun `minden szovegmezo el van nemitva a kodban`() {
        val kod = forrasok()
        var talalt = 0
        for (layout in layoutok()) {
            val szoveg = layout.readText()
            val mezok = Regex("<EditText[\\s\\S]*?>").findAll(szoveg)
            for (mezo in mezok) {
                talalt++
                val id = Regex("android:id=\"@\\+id/([a-z_0-9]+)\"").find(mezo.value)?.groupValues?.get(1)
                assertTrue("azonosito nelkuli EditText itt: ${layout.name}", id != null)
                val nev = camel(id!!)
                val fajl = systemKeyboardFields[id]
                if (fajl != null) {
                    val forras = File(projektGyoker(), "java/hu/steintyqsou/grannylauncher/ui/$fajl").readText()
                    assertTrue(
                        "a(z) `$id` kulso billentyuzetes mezo nem a KeyboardChoice dontese utan jon elo",
                        forras.contains("KeyboardChoice.useSystem(") && forras.contains("if (useSystem) setUpSystemInput()"),
                    )
                    continue
                }
                assertTrue(
                    "a(z) ${layout.name} `$id` mezoje a rendszer billentyuzetere var - " +
                        "vedett modban nem lehet beleirni. Kell: $nev.showSoftInputOnFocus = false",
                    kod.contains("$nev.showSoftInputOnFocus = false"),
                )
                assertTrue(
                    "a(z) `$id` mezo fokuszalhato maradt: a rendszer IME-t hivna elo",
                    kod.contains("$nev.isFocusable = false"),
                )
            }
        }
        // Ha egyszer sem futott le az ellenorzes, a teszt hazudna zoldet.
        assertTrue("nem talaltam egyetlen EditText-et sem - elromlott a kereses?", talalt > 0)
    }

    @Test
    fun `a billentyuzet gombjai a beallitott nyomasmodot koveti`() {
        // A felhasznalo kerte: a hosszu gombnyomas modnak a billentyuzeten is
        // ernie kell. Egy sima setOnClickListener kikerulne a HoldDetectort.
        val kod = File(projektGyoker(), "java/hu/steintyqsou/grannylauncher/ui/KeyboardView.kt").readText()
        assertTrue("a billentyuzet nem hasznalja az onPress-t", kod.contains("onPress(pressMode)"))
        assertTrue(
            "a billentyuzet kozvetlen kattintasfigyelot hasznal - a hosszu nyomas mod kimarad",
            !kod.contains("setOnClickListener"),
        )
    }

    @Test
    fun `nincs tobb rendszer-parbeszedablakos szovegbevitel`() {
        // A regi megoldas: AlertDialog + EditText + rendszerbillentyuzet. Ez
        // pontosan az, ami vedett modban nem mukodik.
        val kod = forrasok()
        assertTrue(
            "maradt setView(...) egy beviteli parbeszedablakhoz",
            !kod.contains("DialogTextInputBinding"),
        )
    }
}
