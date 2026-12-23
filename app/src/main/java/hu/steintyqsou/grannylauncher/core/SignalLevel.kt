package hu.steintyqsou.grannylauncher.core

/**
 * Térerő és Wi-Fi a felső sávban, 0–4 fokozatban — ahogy a telefonokon
 * megszokott: 4 pálcika / 4 ív a legerősebb.
 */
object SignalLevel {

    const val MAX = 4

    /**
     * A Wi-Fi jelerőssége (RSSI, dBm) fokozatokban. A határok a szokásosak:
     * -55 fölött kiváló, -88 alatt alig használható.
     */
    fun wifiLevel(rssi: Int): Int = when {
        rssi == Int.MIN_VALUE || rssi >= 0 -> 0   // ismeretlen / ervenytelen
        rssi >= -55 -> 4
        rssi >= -66 -> 3
        rssi >= -77 -> 2
        rssi >= -88 -> 1
        else -> 0
    }

    /** A rendszer szintje a 0..4 tartományba szorítva (egyes gyártók 5-öt is adnak). */
    fun clamp(level: Int): Int = level.coerceIn(0, MAX)
}
