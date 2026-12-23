package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/**
 * Minden beállítás visszaolvasható-e?
 *
 * A hiba, ami ezt a tesztet kikényszerítette: a `LauncherSettings`-hez új mező
 * került, a `write()` el is mentette — a `read()`-ből viszont kimaradt. A
 * kapcsoló így engedelmesen átbillent, aztán a következő frissítésnél némán
 * visszaugrott. Se kivétel, se logsor; a felhasználó annyit lát, hogy „nem
 * jegyzi meg".
 *
 * Ez a teszt a FORRÁST olvassa, mert a SharedPreferences-hez készülék kellene —
 * a lényeg viszont pont az, ami forrásból is látszik: szerepel-e a mező mindkét
 * irányban.
 */
class SettingsPersistenceTest {

    private val prefsSource: String by lazy {
        val relative = "src/main/java/hu/steintyqsou/grannylauncher/data/LauncherPreferences.kt"
        var dir: File? = File(".").absoluteFile
        while (dir != null) {
            for (candidate in listOf(File(dir, relative), File(dir, "app/$relative"))) {
                if (candidate.isFile) return@lazy candidate.readText()
            }
            dir = dir.parentFile
        }
        error("nem talalom a LauncherPreferences.kt-t")
    }

    /**
     * A `LauncherSettings` PÉLDÁNY-mezői.
     *
     * A statikusakat ki kell szűrni: a companion object konstansai
     * (`DEFAULT_SOS_NAME`, `MIN_LONG_PRESS_MS`) is mezőként látszanak a
     * reflexióban, pedig nem beállítások — az első futásnál pont ezeken bukott
     * el a teszt.
     */
    private fun settingsFields(): List<String> =
        LauncherSettings::class.java.declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) }
            .map { it.name }
            .filterNot { it.startsWith("$") || it == "Companion" }

    private fun block(name: String): String {
        val start = prefsSource.indexOf("fun $name(")
        assertTrue("nincs $name() a forrasban", start >= 0)
        val end = prefsSource.indexOf("\n    fun ", start + 1)
            .let { if (it < 0) prefsSource.length else it }
        return prefsSource.substring(start, end)
    }

    @Test
    fun `minden beallitas szerepel a mentesben`() {
        val write = block("write")
        for (field in settingsFields()) {
            assertTrue("a write() nem menti: $field", write.contains(field))
        }
    }

    @Test
    fun `minden beallitas szerepel a visszaolvasasban`() {
        // Ez az az irany, ami elromlott: mentve volt, olvasva nem.
        val read = block("read")
        for (field in settingsFields()) {
            assertTrue("a read() nem olvassa vissza: $field", read.contains(field))
        }
    }

    @Test
    fun `van mit ellenoriznie`() {
        // Ha a mezolista uresre csuszna, a ket fenti teszt uresben futna es
        // mindig zold lenne - tesztelnenk semmit.
        val fields = settingsFields()
        assertTrue("nem talaltam beallitas-mezoket", fields.size >= 12)
        assertTrue("statikus konstans keveredett a mezok koze", fields.none { it.first().isUpperCase() })
        assertTrue("fingerScrollEnabled" in fields)
        assertTrue("lockScreenEnabled" in fields)
        assertTrue("lockEnabled" in fields)
    }
}
