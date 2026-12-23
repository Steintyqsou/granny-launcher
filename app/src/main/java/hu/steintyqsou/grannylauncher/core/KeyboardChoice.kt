package hu.steintyqsou.grannylauncher.core

import java.util.Locale

/**
 * Melyik billentyűzet írjon: a launcher saját, nagy gombos billentyűzete, vagy
 * a telefoné (külső, pl. Gboard).
 *
 * A saját billentyűzet csak olyan nyelvhez választható, amelyhez van saját
 * kiosztás. A kínai, japán, koreai és a többi nem latin/cirill írás eleve
 * nem ilyen: ott nem betűket ír a felhasználó, hanem kiejtést vagy vonásokat,
 * és szótár ajánl írásjegyet — ezt a telefon billentyűzete tudja. Ezeknél a
 * külső billentyűzet kötelező, a kapcsoló nem kapcsolható ki.
 */
object KeyboardChoice {

    /**
     * Ezekhez a nyelvekhez van saját kiosztás. Latin és cirill nyelv kerülhet
     * ide, amint elkészül a betűsora; addig azoknál is a külső billentyűzet megy.
     */
    val OWN_LAYOUT_LANGUAGES: Set<String> = setOf("hu", "en")

    /** Van-e saját billentyűzet ehhez a nyelvhez. */
    fun ownSupported(language: String): Boolean =
        language.lowercase(Locale.ROOT) in OWN_LAYOUT_LANGUAGES

    /**
     * A telefon billentyűzete kell-e.
     *
     * @param setting a Kezelés menü kapcsolója
     * @param language a launcher nyelve (ISO 639, pl. `hu`, `zh`)
     */
    fun useSystem(setting: Boolean, language: String): Boolean =
        setting || !ownSupported(language)
}
