package hu.steintyqsou.grannylauncher.core

/**
 * Telefonszámok összevetése. A "+36 30 123 4567", a "06 30 123 4567" és a
 * "0036301234567" ugyanaz a hívó — összevetés nélkül a nagyi három különböző
 * ismeretlen számot látna ugyanattól az embertől.
 */
object PhoneNumbers {

    /** Ennyi utolsó számjegy azonosít egy magyar előfizetőt (körzet + szám). */
    const val SIGNIFICANT_DIGITS = 9

    fun digitsOnly(raw: String): String = raw.filter(Char::isDigit)

    /**
     * Összevetési kulcs. Rövid számnál (segélyhívó, ügyfélszolgálat) a teljes
     * szám marad a kulcs — levágva minden háromjegyű hívószám egybe esne.
     */
    fun matchKey(raw: String): String {
        val digits = digitsOnly(raw)
        return if (digits.length <= SIGNIFICANT_DIGITS) digits else digits.takeLast(SIGNIFICANT_DIGITS)
    }

    fun sameNumber(a: String, b: String): Boolean {
        val ka = matchKey(a)
        val kb = matchKey(b)
        // Ket ures kulcs nem "ugyanaz a szam": az ismeretlen hivo nem egyezik meg
        // egy masik ismeretlen hivoval.
        return ka.isNotEmpty() && ka == kb
    }

    /** Tárcsázható-e egyáltalán. A `*`, `#` és a `+` is szabályos. */
    fun isDialable(raw: String): Boolean =
        raw.isNotBlank() && raw.any(Char::isDigit) &&
            raw.all { it.isDigit() || it in "+*#-() ." }
}
