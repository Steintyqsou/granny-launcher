package hu.steintyqsou.grannylauncher.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A rádiós kód végrehajtásának BEKÖTÉSE.
 *
 * Két dolog nem csúszhat el, és egyik sem látszik a képernyőn:
 *  - a tanuló képernyőn a gomb NEM hajthatja végre a műveletet (különben a
 *    betanítás közben hívás indulna),
 *  - idegen feladótól nem fogadunk el kódot (a portra bárki küldhet, aki
 *    ugyanazon a Wi-Fi-n van).
 */
class RadioWiringTest {

    private fun forras(nev: String): String {
        val relativ = "src/main/java/hu/steintyqsou/grannylauncher/$nev"
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            for (jelolt in listOf(File(dir, relativ), File(dir, "app/$relativ"))) {
                if (jelolt.isFile) return jelolt.readText()
            }
            dir = dir.parentFile
        }
        throw AssertionError("nem talalom: $nev")
    }

    private fun handle(): String {
        val kod = forras("radio/RadioService.kt")
        val kezdet = kod.indexOf("private fun handle(")
        assertTrue("nincs handle a RadioService-ben", kezdet >= 0)
        return kod.substring(kezdet, kod.indexOf("\n    private fun stopListening", kezdet))
    }

    @Test
    fun `tanulo modban nem hajtja vegre`() {
        val test = handle()
        val orzes = test.indexOf("RadioHub.learning")
        val vegrehajtas = test.indexOf("executor.run(")
        assertTrue("a tanulo mod nincs ellenorizve:\n$test", orzes >= 0)
        assertTrue("a vegrehajtas nincs a kodban:\n$test", vegrehajtas >= 0)
        assertTrue(
            "a vegrehajtas MEGELOZI a tanulo mod ellenorzeset:\n$test",
            orzes < vegrehajtas,
        )
    }

    @Test
    fun `idegen feladotol nem fogadunk el kodot`() {
        val test = handle()
        assertTrue(
            "a feladó címe nincs ellenorizve - barki inditihatna hivast a wifirol:\n$test",
            test.contains("radioAddress"),
        )
    }

    @Test
    fun `az ismetles-fek a vegrehajtas elott van`() {
        // A tavirányítók ismetelnek: egy gombnyomas 5-20 csomag. Fek nelkul
        // egy megnyomasbol ot hivas lenne.
        val test = handle()
        val fek = test.indexOf("shouldAct(")
        val vegrehajtas = test.indexOf("executor.run(")
        assertTrue("nincs ismetles-fek:\n$test", fek in 0 until vegrehajtas)
    }

    @Test
    fun `a figyeles ebren tartja a processzort`() {
        // Ez volt a hiba: a wifi-zar csak a RADIOT tartja eletben. Lecsukott
        // kepernyonel a CPU elalszik, a blokkolo receive() szal meg sem kapja a
        // csomagot - a hid kuld, es a telefon nem reagal. Semmi nem jelzi.
        val kod = forras("radio/RadioService.kt")
        assertTrue(
            "nincs PARTIAL_WAKE_LOCK: alvo telefonnal elvesznek a kodok",
            kod.contains("PowerManager.PARTIAL_WAKE_LOCK"),
        )
        assertTrue(
            "az ebrentarto zar nincs elengedve leallaskor",
            kod.contains("wakeLock?.release()"),
        )
    }

    @Test
    fun `a vegrehajto a kihangositas-szabalyt kerdezi`() {
        // Beallitastol FUGGETLENUL: a radios hivas es fogadas mindig
        // kihangosit. Ha ez egy `if (autoSpeaker)`-re csuszna vissza, a
        // kikapcsolt beallitas nema hivast adna egy nyakban logo jeladonal.
        val kod = forras("radio/RadioExecutor.kt")
        assertTrue(
            "a vegrehajto nem a RemoteSpeaker szabalyt hasznalja",
            kod.contains("RemoteSpeaker.required("),
        )
        assertTrue(
            "a kihangositas a beallitastol fugg",
            !kod.contains("autoSpeaker"),
        )
    }

    @Test
    fun `a kihangositas NEM a kepernyotol fugg`() {
        // A radios gombot akkor nyomjak meg, amikor a telefon nincs kezben -
        // lehet, hogy nincs is elotérben kepernyo. Ha a hangszoro kapcsolasa a
        // MainActivity-ben ulne, a hivas letrejonne, es a masik fel hiaba
        // beszelne. Ezert a gondozo a folyamat szintjen fut, es a
        // radio-szolgaltatas is elinditja.
        val activity = forras("ui/MainActivity.kt")
        assertTrue(
            "a MainActivity meg mindig maga utemezi a kihangositast",
            !activity.contains("applyAutoSpeaker"),
        )
        val service = forras("radio/RadioService.kt")
        assertTrue(
            "a radio-szolgaltatas nem inditja el a kihangositas gondozojat",
            service.contains("SpeakerKeeper.attach("),
        )
    }
}
