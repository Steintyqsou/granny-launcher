package hu.steintyqsou.grannylauncher.core

import java.util.Locale

/**
 * A névjegyzék betűrácsa a launcher nyelvén.
 *
 * Magyarul a teljes magyar ábécé a többjegyű betűkkel ([HungarianAlphabet]);
 * angolul az A–Z, egyjegyű betűkkel. A rács mindkét esetben egy képernyőre fér.
 */
object ContactAlphabet {

    val ENGLISH_LETTERS: List<String> = ('A'..'Z').map { it.toString() }

    private val ENGLISH_TITLES = setOf("dr.", "dr", "mr.", "mr", "mrs.", "mrs", "ms.", "ms", "prof.")

    fun letters(lang: AppLanguage): List<String> = when (lang) {
        AppLanguage.HU -> HungarianAlphabet.LETTERS
        AppLanguage.EN -> ENGLISH_LETTERS
    }

    /** Mely betűk alatt kell megtalálni ezt a nevet (minden szava kezdőbetűje). */
    fun clustersOf(name: String, lang: AppLanguage): Set<String> = when (lang) {
        AppLanguage.HU -> HungarianAlphabet.clustersOf(name)
        AppLanguage.EN ->
            name.split(' ')
                .filter { it.isNotBlank() && it.lowercase(Locale.ROOT) !in ENGLISH_TITLES }
                .mapNotNull { word -> word.firstOrNull()?.let { baseLetter(it) } }
                .filterTo(mutableSetOf()) { it in ENGLISH_LETTERS }
    }

    /** Ékezetes kezdőbetű (pl. „Élise”) az alapbetűje alá kerül angol rácsban. */
    private fun baseLetter(c: Char): String =
        java.text.Normalizer.normalize(c.toString(), java.text.Normalizer.Form.NFD)
            .first().uppercaseChar().toString()
}
