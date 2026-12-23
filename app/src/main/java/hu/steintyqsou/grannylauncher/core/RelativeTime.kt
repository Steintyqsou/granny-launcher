package hu.steintyqsou.grannylauncher.core

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Időcímke a híváslistához és az üzenetekhez: ma "14:20", tegnap "Tegnap", a
 * héten "hétfő", azon túl "márc. 3.".
 *
 * A csapda: a "tegnap" NEM az, hogy 24 óránál régebbi. Éjjel fél egykor a tegnap
 * este tizenegykor érkezett üzenet másfél órás — mégis tegnapi; a ma hajnali
 * egykor érkezett pedig mai. Naptári napokat kell összevetni, nem eltelt időt,
 * és a különbség pont az éjszakai órákban látszik, amikor senki nem teszteli.
 */
object RelativeTime {

    private val HU: Locale = Locale.forLanguageTag("hu-HU")

    private val DAY_NAMES = mapOf(
        Calendar.MONDAY to "hétfő",
        Calendar.TUESDAY to "kedd",
        Calendar.WEDNESDAY to "szerda",
        Calendar.THURSDAY to "csütörtök",
        Calendar.FRIDAY to "péntek",
        Calendar.SATURDAY to "szombat",
        Calendar.SUNDAY to "vasárnap",
    )

    private val SHORT_MONTHS = listOf(
        "jan.", "febr.", "márc.", "ápr.", "máj.", "jún.",
        "júl.", "aug.", "szept.", "okt.", "nov.", "dec.",
    )

    private val EN_DAY_NAMES = mapOf(
        Calendar.MONDAY to "Monday",
        Calendar.TUESDAY to "Tuesday",
        Calendar.WEDNESDAY to "Wednesday",
        Calendar.THURSDAY to "Thursday",
        Calendar.FRIDAY to "Friday",
        Calendar.SATURDAY to "Saturday",
        Calendar.SUNDAY to "Sunday",
    )

    private val EN_SHORT_MONTHS = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    fun label(timestamp: Long, now: Long, zone: TimeZone, lang: AppLanguage = AppLanguage.HU): String {
        val diff = dayDifference(timestamp, now, zone)
        val day = fieldOf(timestamp, zone, Calendar.DAY_OF_MONTH)
        val month = fieldOf(timestamp, zone, Calendar.MONTH)
        val weekday = fieldOf(timestamp, zone, Calendar.DAY_OF_WEEK)
        return when (lang) {
            AppLanguage.HU -> when {
                diff == 0L -> ClockFormat.time(timestamp, zone, HU)
                diff == 1L -> "Tegnap"
                diff in 2L..6L -> DAY_NAMES[weekday].orEmpty()
                else -> "${SHORT_MONTHS[month]} $day."
            }
            AppLanguage.EN -> when {
                diff == 0L -> ClockFormat.time(timestamp, zone, lang.locale)
                diff == 1L -> "Yesterday"
                diff in 2L..6L -> EN_DAY_NAMES[weekday].orEmpty()
                else -> "${EN_SHORT_MONTHS[month]} $day"
            }
        }
    }

    /** Hány naptári nappal korábbi a [timestamp] a [now]-hoz képest. Jövőre 0. */
    fun dayDifference(timestamp: Long, now: Long, zone: TimeZone): Long {
        val a = startOfDay(timestamp, zone)
        val b = startOfDay(now, zone)
        if (a >= b) return 0
        return TimeUnit.MILLISECONDS.toDays(b - a)
    }

    private fun startOfDay(timestamp: Long, zone: TimeZone): Long =
        Calendar.getInstance(zone, HU).apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun fieldOf(timestamp: Long, zone: TimeZone, field: Int): Int =
        Calendar.getInstance(zone, HU).apply { timeInMillis = timestamp }.get(field)
}
