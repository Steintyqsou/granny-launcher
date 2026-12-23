package hu.steintyqsou.grannylauncher.core

import java.util.Locale

/**
 * A launcher nyelve. A felület szövegei a `values-xx` fájlokból jönnek; ami
 * itt van, az a KÓDBAN előálló szöveg (időcímke, dátum, híváslista-felirat,
 * névjegyrács ábécéje, billentyűzet betűsora) — ezek nyelvenként mások.
 *
 * Új nyelv: ide egy sor, egy `values-xx/strings.xml`, és ahol a `when` nem
 * fedi le (ábécé, billentyűzet), ott vagy saját kiosztás, vagy a telefon
 * billentyűzete ([KeyboardChoice]).
 */
enum class AppLanguage(val code: String, val locale: Locale, val nativeName: String) {
    HU("hu", Locale.forLanguageTag("hu-HU"), "Magyar"),
    EN("en", Locale.forLanguageTag("en-GB"), "English");

    companion object {
        /** A választható nyelvek, a választó képernyő sorrendjében. */
        val SELECTABLE: List<AppLanguage> = listOf(HU, EN)

        /** Ismeretlen nyelvkódra a magyar — ez az alap, minden szöveg megvan hozzá. */
        fun of(code: String?): AppLanguage =
            values().firstOrNull { it.code.equals(code?.substringBefore('-'), ignoreCase = true) } ?: HU
    }
}
