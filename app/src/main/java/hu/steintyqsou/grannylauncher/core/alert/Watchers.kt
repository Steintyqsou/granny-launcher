package hu.steintyqsou.grannylauncher.core.alert

/**
 * Az akkumulátor-események kitalálása a rendszer akku-jelentéseiből.
 *
 * A rendszer percenként többször is jelent; egy küszöböt átlépve viszont csak
 * EGYSZER szólunk, és csak akkor élesedik újra, ha a szint visszament a küszöb
 * fölé (+[REARM_MARGIN]) vagy töltőre került. Különben 19% és 20% között
 * ingadozva minden jelentés üzenetet küldene.
 *
 * Az első jelentés csak alapállapot: induláskor nem jön „töltőre tették".
 */
class BatteryWatch {

    private var known = false
    private var plugged = false
    private var lowSent = false
    private var criticalSent = false
    private var fullSent = false

    fun update(percent: Int, isPlugged: Boolean, low: Int, critical: Int): List<AlertEvent> {
        val out = mutableListOf<AlertEvent>()
        if (!known) {
            known = true
            plugged = isPlugged
            // Az indulaskori allapotot "mar jelentettnek" vesszuk: ujrainditas
            // utan nem jon azonnal akku-riasztas arrol, amirol mar szoltunk.
            lowSent = percent <= low
            criticalSent = percent <= critical
            fullSent = isPlugged && percent >= 100
            return out
        }
        if (isPlugged != plugged) {
            out += if (isPlugged) AlertEvent.CHARGER_CONNECTED else AlertEvent.CHARGER_DISCONNECTED
            plugged = isPlugged
        }
        if (isPlugged || percent > low + REARM_MARGIN) lowSent = false
        if (isPlugged || percent > critical + REARM_MARGIN) criticalSent = false
        if (!isPlugged || percent < FULL_REARM) fullSent = false

        if (!isPlugged && percent <= critical && !criticalSent) {
            out += AlertEvent.BATTERY_CRITICAL
            criticalSent = true
            lowSent = true
        } else if (!isPlugged && percent <= low && !lowSent) {
            out += AlertEvent.BATTERY_LOW
            lowSent = true
        }
        if (isPlugged && percent >= 100 && !fullSent) {
            out += AlertEvent.BATTERY_FULL
            fullSent = true
        }
        return out
    }

    companion object {
        const val REARM_MARGIN = 3
        const val FULL_REARM = 95
    }
}

/**
 * A rádiós híd elérhetősége, a jelentkezésekre (PING) adott válaszokból.
 *
 * Nem időre megy, hanem a válasz nélkül maradt jelentkezések SZÁMÁRA: mély
 * alvásban a rendszer ritkítja az ébresztéseket, és két jelentkezés között
 * akár percek telnek el. Időhatárral ilyenkor tévesen jelvesztést jeleznénk.
 *
 * Bármilyen csomag a hídtól (pong, életjel, kód) élő kapcsolatnak számít.
 */
class BridgeLink(private val missesForLoss: Int = DEFAULT_MISSES) {

    enum class State { UNKNOWN, UP, DOWN }

    var state: State = State.UNKNOWN
        private set

    private var unanswered = 0
    private var lossReported = false

    /** Elment egy PING. Ha ezzel jelvesztés lett, [AlertEvent.BRIDGE_LOST]. */
    @Synchronized
    fun onPingSent(): AlertEvent? {
        unanswered++
        if (unanswered >= missesForLoss && state != State.DOWN) {
            val wasUp = state == State.UP
            state = State.DOWN
            lossReported = wasUp
            // Induláskor (UNKNOWN) nem riasztunk: lehet, hogy a híd még el sem
            // indult, vagy a telefon még nem csatlakozott a Wi-Fi-re. Ha soha
            // nem volt jel, az a beállítás hibája, nem esemény.
            return if (wasUp) AlertEvent.BRIDGE_LOST else null
        }
        return null
    }

    /** Csomag jött a hídtól. Ha ezzel visszatért a jel, [AlertEvent.BRIDGE_RESTORED]. */
    @Synchronized
    fun onReply(): AlertEvent? {
        unanswered = 0
        val restored = lossReported
        lossReported = false
        state = State.UP
        return if (restored) AlertEvent.BRIDGE_RESTORED else null
    }

    /** A figyelés leállt (nincs több rádiós gomb): nem riasztás, csak alapállapot. */
    @Synchronized
    fun reset() {
        unanswered = 0
        lossReported = false
        state = State.UNKNOWN
    }

    companion object {
        const val DEFAULT_MISSES = 3
    }
}
