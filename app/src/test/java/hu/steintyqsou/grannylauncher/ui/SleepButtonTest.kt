package hu.steintyqsou.grannylauncher.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * A kijelzőt lekapcsoló négyzet.
 *
 * A készülékről kiszerelték a bekapcsológombot: ha ez a gomb elveszik vagy
 * elcsúszik, a képernyőt nem lehet lealtatni — és ez a hiba csak akkor derül
 * ki, amikor valaki már használja a telefont.
 */
class SleepButtonTest {

    private fun gyoker(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            for (jelolt in listOf(File(dir, "src/main"), File(dir, "app/src/main"))) {
                if (jelolt.isDirectory) return jelolt
            }
            dir = dir.parentFile
        }
        throw AssertionError("nem talalom a forrasokat")
    }

    private fun sleepButton(): Element {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = factory.newDocumentBuilder().parse(File(gyoker(), "res/layout/fragment_home.xml"))
        val nodes = doc.getElementsByTagName("View")
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            if (element.getAttributeNS(ANDROID, "id").endsWith("/sleep_button")) return element
        }
        throw AssertionError("nincs sleep_button a kezdolapon")
    }

    @Test
    fun `a negyzet az ora tetejehez all`() {
        assertEquals("@id/clock", sleepButton().getAttributeNS(ANDROID, "layout_alignTop"))
    }

    @Test
    fun `a negyzet fix meretu, es tenyleg negyzet`() {
        // A meretet korabban kodbol szamoltuk az ora es a datum helyzetebol.
        // Az elrendezes-figyelo ujrameretezett, az ujabb elrendezest szult, es
        // a kepernyo KIFAGYOTT. Fix meret: nincs kor, nincs mit elrontani.
        val gomb = sleepButton()
        val szelesseg = gomb.getAttributeNS(ANDROID, "layout_width")
        val magassag = gomb.getAttributeNS(ANDROID, "layout_height")
        assertEquals("a negyzet nem negyzet", szelesseg, magassag)
        assertTrue(
            "a meret `$szelesseg` - fix ertek kell, nem szarmaztatott",
            szelesseg.startsWith("@dimen/"),
        )

        // Es a kodban ne maradjon meretezo gepezet.
        val kod = File(gyoker(), "java/hu/steintyqsou/grannylauncher/ui/HomeFragment.kt").readText()
        assertTrue(
            "maradt elrendezes-figyelo a kezdolapon - ez fagyasztotta ki a kepernyot",
            !kod.contains("addOnLayoutChangeListener"),
        )
    }

    @Test
    fun `a negyzet a kepernyo jobb szelehez all`() {
        assertEquals("true", sleepButton().getAttributeNS(ANDROID, "layout_alignParentEnd"))
    }

    @Test
    fun `a negyzet meg is nyomhato`() {
        // Hattér és `clickable` nelkul csak egy szurke folt lenne.
        val gomb = sleepButton()
        assertEquals("true", gomb.getAttributeNS(ANDROID, "clickable"))
        assertTrue(gomb.getAttributeNS(ANDROID, "background").isNotEmpty())
    }

    @Test
    fun `admin modban eltunik`() {
        // Ott a fogaskerek es a ket admin ikon foglalja a jobb szelet.
        val kod = File(gyoker(), "java/hu/steintyqsou/grannylauncher/ui/HomeFragment.kt").readText()
        assertTrue(
            "a negyzet admin modban is kint marad",
            kod.contains("binding.sleepButton.visibility = if (host.adminMode) View.GONE"),
        )
    }

    @Test
    fun `a lekapcsolas az orzore epul`() {
        // Rendszergazdai jog nelkul egy app csak akadalymentesitesi szolgaltataskent
        // tudja leoltani a kijelzot. A "nulla idotullepes" trukk a
        // rendszerbeallitast irna at, es ott is maradna.
        val kod = File(gyoker(), "java/hu/steintyqsou/grannylauncher/guard/LockController.kt").readText()
        assertTrue("nincs lockScreen a LockControllerben", kod.contains("fun lockScreen()"))
        assertTrue("a lekapcsolas nem az orzon megy", kod.contains("GuardService.instance?.lockScreen()"))

        val orzo = File(gyoker(), "java/hu/steintyqsou/grannylauncher/guard/GuardService.kt").readText()
        assertTrue("az orzo nem a GLOBAL_ACTION_LOCK_SCREEN-t hasznalja", orzo.contains("GLOBAL_ACTION_LOCK_SCREEN"))
    }

    @Test
    fun `eszkozgazdai jog nem maradt`() {
        // A cel: adb es gyari visszaallitas nelkul telepitheto launcher.
        val manifest = File(gyoker(), "AndroidManifest.xml").readText()
        assertTrue("rendszergazdai jog kerult a manifestbe", !manifest.contains("BIND_DEVICE_ADMIN"))
        assertTrue("lockTaskMode kerult a manifestbe", !manifest.contains("lockTaskMode"))
        assertTrue("az orzo nincs a manifestben", manifest.contains(".guard.GuardService"))
        assertTrue("nem akadalymentesitesi kotes", manifest.contains("BIND_ACCESSIBILITY_SERVICE"))

        val xml = File(gyoker(), "res/xml/guard_service.xml").readText()
        assertTrue("az orzo olvassa az ablakok tartalmat", xml.contains("canRetrieveWindowContent=\"false\""))
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
    }
}
