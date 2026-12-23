package hu.steintyqsou.grannylauncher.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * A ▲/▼ nyilak a tartalom MELLETT állnak, nem fölötte.
 *
 * A `view_scroll_arrows` egy fix szélességű oszlop, `match_parent` magassággal.
 * `FrameLayout`-ba téve ráfekszik a listára: eltakarja a sorokat, és a
 * koppintás a nyílra megy ahelyett, amit a felhasználó lát. A szerkesztő
 * előnézetében ez nem tűnik fel — csak eszközön, hosszú listánál.
 */
class ScrollArrowsLayoutTest {

    private fun layoutDir(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            for (jelolt in listOf(File(dir, "src/main/res/layout"), File(dir, "app/src/main/res/layout"))) {
                if (jelolt.isDirectory) return jelolt
            }
            dir = dir.parentFile
        }
        throw AssertionError("nem talalom a layout mappat")
    }

    @Test
    fun `a nyilak vizszintes sorban allnak a tartalom mellett`() {
        // Nevtér-tudatosan kell elemezni, kulonben az `android:orientation`
        // uresen jon vissza - es a teszt egy jo layoutot bukna meg.
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val builder = factory.newDocumentBuilder()
        var talalt = 0

        for (fajl in layoutDir().listFiles().orEmpty().filter { it.extension == "xml" }) {
            val szoveg = fajl.readText()
            if ("view_scroll_arrows" !in szoveg) continue
            val doc = builder.parse(fajl)
            val includes = doc.getElementsByTagName("include")
            for (i in 0 until includes.length) {
                val include = includes.item(i) as Element
                if (!include.getAttribute("layout").endsWith("view_scroll_arrows")) continue
                talalt++

                val szulo = include.parentNode
                assertTrue("${fajl.name}: a nyilaknak van szulo eleme", szulo is Element)
                val szuloNev = (szulo as Element).tagName
                assertEquals(
                    "${fajl.name}: a nyilak $szuloNev-ban vannak. Fix szelessegu oszlop " +
                        "lévén rafekszenek a tartalomra - vizszintes LinearLayout kell.",
                    "LinearLayout",
                    szuloNev,
                )
                assertEquals(
                    "${fajl.name}: a nyilakat tarto LinearLayout nem vizszintes",
                    "horizontal",
                    szulo.getAttributeNS(ANDROID, "orientation"),
                )
            }
        }
        assertTrue("egyetlen nyil-parat sem talaltam - elromlott a kereses?", talalt > 0)
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
    }
}
