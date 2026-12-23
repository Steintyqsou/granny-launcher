package hu.steintyqsou.grannylauncher.core

/**
 * A hívás négy állapota.
 *
 * A [DIALING] azért van külön, mert nélküle a legdrágább hiba csúszik be: az
 * Android `OFFHOOK` állapota kimenő hívásnál már a TÁRCSÁZÁSKOR megjelenik, nem
 * akkor, amikor a másik fél felveszi. Egy állapotba vonva a kettőt a vonalidő a
 * kicsengés alatt indulna, és a kihangosítás azelőtt kapcsolna, hogy bárki
 * beleszólna a telefonba — mindkettő hihetően nézne ki, és mindkettő rossz.
 */
enum class CallPhase {
    /** Nincs hívás. */
    IDLE,

    /** Csengetnek minket, még nem vettük fel. */
    RINGING,

    /** Mi hívunk, kicseng — a másik fél MÉG NEM vette fel. */
    DIALING,

    /** A vonal létrejött: innentől beszélnek. */
    ACTIVE,
}

/** A vonalban töltött idő. Csak az [CallPhase.ACTIVE] számít bele. */
object CallTiming {

    /**
     * @param connectTimeMillis amikor a másik fél felvette (0, ha még nem)
     * @return eltelt ezredmásodperc, sosem negatív
     */
    fun elapsed(connectTimeMillis: Long, nowMillis: Long): Long {
        if (connectTimeMillis <= 0L) return 0L
        return (nowMillis - connectTimeMillis).coerceAtLeast(0L)
    }

    fun isConnected(connectTimeMillis: Long): Boolean = connectTimeMillis > 0L
}
