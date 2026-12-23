package hu.steintyqsou.grannylauncher.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * A kezdőképernyő órája és dátuma. Minden bemenet (idő, zóna, nyelv) paraméter,
 * hogy a formázás öntesztelhető legyen a gép beállításaitól függetlenül.
 *
 * A két minta, amit itt el lehet rontani úgy, hogy évekig nem derül ki:
 *  - `YYYY` a `yyyy` helyett: ISO hét-év. 2019. december 30-ra 2020-at ír.
 *  - `hh` a `HH` helyett: 12 órás. 13:05-ből "01:05" lesz, dél és éjfél összemosva.
 */
object ClockFormat {

    val HUNGARIAN: Locale = Locale.forLanguageTag("hu-HU")

    private const val TIME_PATTERN = "HH:mm"
    private const val DATE_PATTERN = "yyyy. MMMM d., EEEE"
    private const val EN_DATE_PATTERN = "EEEE, d MMMM yyyy"

    fun time(epochMillis: Long, zone: TimeZone, locale: Locale = HUNGARIAN): String =
        format(TIME_PATTERN, epochMillis, zone, locale)

    fun date(epochMillis: Long, zone: TimeZone, locale: Locale = HUNGARIAN): String =
        format(DATE_PATTERN, epochMillis, zone, locale)

    /** A dátum a launcher nyelvén: „2026. október 10., szombat” / „Saturday, 10 October 2026”. */
    fun date(epochMillis: Long, zone: TimeZone, lang: AppLanguage): String = when (lang) {
        AppLanguage.HU -> format(DATE_PATTERN, epochMillis, zone, lang.locale)
        AppLanguage.EN -> format(EN_DATE_PATTERN, epochMillis, zone, lang.locale)
    }

    /** Hány ezredmásodperc múlva vált a perc — ennyit vár az óra frissítője. */
    fun millisUntilNextMinute(epochMillis: Long): Long {
        val intoMinute = Math.floorMod(epochMillis, 60_000L)
        return 60_000L - intoMinute
    }

    private fun format(pattern: String, epochMillis: Long, zone: TimeZone, locale: Locale): String =
        SimpleDateFormat(pattern, locale)
            .apply { timeZone = zone }
            .format(Date(epochMillis))
}
