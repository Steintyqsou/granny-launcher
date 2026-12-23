package hu.steintyqsou.grannylauncher.core

/**
 * Ugyanarra a gombnyomásra CSAK EGYSZER cselekedjünk.
 *
 * A 433 MHz-es távirányítók ismételnek: egy gombnyomás 5–20 azonos csomagot
 * szül, és nyomva tartva folyamatosan küld. Fék nélkül egy megnyomásból öt
 * hívás lenne.
 *
 * **Globális fék SZÁNDÉKOSAN nincs.** A referencia-app két hívás közé 5
 * másodperc rést tett — itt az kárt okozna: a „Felvesz" után a „Lerak" egy
 * MÁSIK gomb, és pont egymás után jön. Az azonos kódra vonatkozó türelmi idő
 * viszont pontosan az ismétlést fogja meg.
 *
 * Az óra kívülről jön, hogy determinisztikusan tesztelhető legyen.
 */
class RadioDispatcher(private val perCodeCooldownMs: Long = DEFAULT_COOLDOWN_MS) {

    private val lastByCode = HashMap<Long, Long>()

    fun shouldAct(code: Long, nowMs: Long): Boolean {
        val last = lastByCode[code]
        if (last != null && nowMs - last < perCodeCooldownMs) return false
        lastByCode[code] = nowMs
        return true
    }

    fun reset() = lastByCode.clear()

    companion object {
        /** Ennyi ideig ugyanaz a gomb nem cselekszik újra. */
        const val DEFAULT_COOLDOWN_MS = 5_000L
    }
}

/**
 * Fusson-e egyáltalán a rádió-figyelés?
 *
 * Csak akkor, ha van mit figyelni: legalább egy betanított gomb, vagy épp
 * nyitva a tanuló képernyő (különben az ELSŐ gombot soha nem lehetne
 * betanítani). Enélkül egy soha nem használt rádió tartaná ébren a Wi-Fi-t —
 * és egy állandó értesítés ülne a telefonon, ok nélkül.
 */
object RadioPolicy {

    /**
     * Bekapcsolt hídnál folyamatosan figyelünk (gomb nélkül is: így látszik, ha
     * a híd eltűnt). A tanuló képernyő kikapcsolt hídnál is figyel.
     */
    fun shouldListen(enabled: Boolean, learning: Boolean): Boolean = enabled || learning
}
