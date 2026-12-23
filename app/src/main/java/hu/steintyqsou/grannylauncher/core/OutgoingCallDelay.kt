package hu.steintyqsou.grannylauncher.core

/**
 * A képernyőről indított hívás késleltetése.
 *
 * A nagy gombok könnyen eltalálhatók — véletlenül is. A késleltetés alatt a
 * hívás még visszavonható: kiírja, kit hív, és visszaszámol. A hosszú
 * gombnyomás mód ugyanezt védi a másik oldalról (nehezebb elindítani); ez itt
 * azt adja, hogy a MÁR elindított hívás is megállítható.
 *
 * **Csak a képernyőről indított hívásra vonatkozik.** Az SOS-nek saját
 * visszaszámlálása van, a rádiós gomb és az automatikus fogadás pedig pont
 * azért van, hogy azonnal történjen valami — ott a késleltetés ártana.
 */
object OutgoingCallDelay {

    const val DEFAULT_SECONDS = 10
    const val MIN_SECONDS = 1
    const val MAX_SECONDS = 30

    /**
     * A beírt érték. Üres, hibás vagy határon kívüli szövegből null.
     *
     * Csak számjegy: a `toIntOrNull` elfogadná a `+5`-öt is (a saját
     * billentyűzeten van `+` gomb), és az elmentett érték már másképp nézne ki,
     * mint amit a felhasználó beírt.
     */
    fun parseSeconds(text: String): Int? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || !trimmed.all { it.isDigit() }) return null
        return trimmed.toIntOrNull()?.takeIf { it in MIN_SECONDS..MAX_SECONDS }
    }

    /**
     * Hány másodpercet várjunk a hívás előtt?
     *
     * @return 0, ha azonnal kell hívni
     */
    fun secondsFor(enabled: Boolean, seconds: Int): Int = when {
        !enabled -> 0
        // Elromlott vagy regi mentesbol jovo ertek: inkabb az alapertelmezett,
        // mint egy 0 masodperces "kesleltetes", ami nemán kikapcsolja a vedelmet.
        seconds < MIN_SECONDS || seconds > MAX_SECONDS -> DEFAULT_SECONDS
        else -> seconds
    }
}
