package hu.steintyqsou.grannylauncher.core

/**
 * A vonalidő kiírása: mióta él a hívás.
 *
 * A számlálás a VONAL LÉTREJÖTTÉTŐL megy, nem a tárcsázástól — a kicsengés
 * ideje nem beszélgetés, és a nagyi számára az a másodperc számít, amióta
 * tényleg hallja a másikat.
 */
object CallDuration {

    /** `0:07`, `12:34`, egy órán túl `1:02:03`. */
    fun format(elapsedMillis: Long): String {
        // Ora-atallitas vagy elszallt idobelyeg konnyen negativot ad; onnan
        // "-1:-7" lenne, ami hihetoen nez ki es semmit nem jelent.
        val total = (elapsedMillis / 1000).coerceAtLeast(0)
        val seconds = total % 60
        val minutes = (total / 60) % 60
        val hours = total / 3600

        return if (hours > 0) {
            "$hours:${two(minutes)}:${two(seconds)}"
        } else {
            "$minutes:${two(seconds)}"
        }
    }

    /** Ennyi ezredmásodperc múlva vált a másodperc — ennyit vár a frissítő. */
    fun millisUntilNextSecond(elapsedMillis: Long): Long {
        val intoSecond = Math.floorMod(elapsedMillis, 1_000L)
        return 1_000L - intoSecond
    }

    private fun two(value: Long): String = if (value < 10) "0$value" else "$value"
}
