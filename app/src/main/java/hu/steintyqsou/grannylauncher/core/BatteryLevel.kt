package hu.steintyqsou.grannylauncher.core

/**
 * Az akkumulátor töltöttsége és a „Töltsd fel" figyelmeztetés.
 *
 * A százalék önmagában nem szól senkinek: a nagyi elolvassa, hogy 12%, és nem
 * tudja, hogy az kevés. Ezért a küszöb alatt nem szám áll a sávban, hanem egy
 * felszólítás — pirosan, minden képernyőn.
 */
object BatteryLevel {

    /** Ezen a szinten és alatta figyelmeztetünk. */
    const val LOW_PERCENT = 15

    /**
     * A töltöttség százalékban a rendszer nyers adataiból.
     *
     * @return null, ha az adat értelmetlen — ilyenkor a sáv marad a régi
     *   értéken, nem ír ki 0%-ot. A hamis „0%" pont az a hiba lenne, ami miatt
     *   valaki feleslegesen tölteni rohan.
     */
    fun percentOf(level: Int, scale: Int): Int? {
        if (level < 0 || scale <= 0) return null
        return (level * 100 / scale).coerceIn(0, 100)
    }

    fun isLow(percent: Int): Boolean = percent <= LOW_PERCENT

    /**
     * Töltőn van-e. A „csatlakoztatva" számít, nem a „töltődik" állapot: tele
     * akkunál a rendszer már nem tölt, de a telefon a töltőn van — a villa
     * ikon akkor se tűnjön el.
     */
    fun isCharging(plugged: Int): Boolean = plugged > 0

    /**
     * Kell-e a piros „Töltsd fel!". Töltés közben nem: a nagyi már megtette,
     * amit kellett, és a piros felirat csak megijesztené.
     */
    fun warns(percent: Int, charging: Boolean): Boolean = isLow(percent) && !charging
}
