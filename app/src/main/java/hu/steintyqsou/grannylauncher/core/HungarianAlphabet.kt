package hu.steintyqsou.grannylauncher.core

import java.util.Locale

/**
 * A névjegyzék betűrácsa. Magyar ábécé, a többjegyű betűkkel együtt.
 *
 * A rács azért létezik, hogy ne kelljen görgetni és gépelni: a felhasználó egy
 * betűt nyom, és csak az oda tartozó neveket látja.
 */
object HungarianAlphabet {

    val LETTERS: List<String> = listOf(
        "A", "Á", "B", "C", "CS", "D", "DZ", "DZS", "E", "É", "F", "G", "GY",
        "H", "I", "Í", "J", "K", "L", "LY", "M", "N", "NY", "O", "Ó", "Ö", "Ő",
        "P", "Q", "R", "S", "SZ", "T", "TY", "U", "Ú", "Ü", "Ű", "V", "W", "X",
        "Y", "Z", "ZS",
    )

    /**
     * A leghosszabb egyezés SZÁMÍT: a "DZS"-t a "DZ" és a "D" ELŐTT kell nézni,
     * különben a "Dzsingisz" a D alá kerül, és a DZS betű örökre üres marad —
     * hiba nélkül, csak épp sosem találja meg a keresett nevet.
     */
    private val DIGRAPHS: List<String> =
        listOf("DZS", "CS", "DZ", "GY", "LY", "NY", "SZ", "TY", "ZS")

    private val TITLES = setOf("dr.", "dr", "id.", "ifj.", "özv.", "prof.")

    fun startCluster(word: String): String {
        if (word.isEmpty()) return ""
        val upper = word.uppercase(Locale.forLanguageTag("hu-HU"))
        return DIGRAPHS.firstOrNull { upper.startsWith(it) } ?: upper.substring(0, 1)
    }

    /** A címeket ("Dr.") kihagyjuk: a "Dr. Nagy István" a N alatt keresendő. */
    fun indexableWords(name: String): List<String> =
        name.split(' ')
            .filter { it.isNotBlank() && it.lowercase(Locale.ROOT) !in TITLES }

    /** Egy név minden szava indexelve van: a "Kovács Kata" a K alatt is, meg a K alatt is. */
    fun clustersOf(name: String): Set<String> =
        indexableWords(name).map(::startCluster).filterTo(mutableSetOf()) { it.isNotEmpty() }

    fun matches(names: List<String>, letter: String): List<String> =
        names.filter { letter in clustersOf(it) }
}
