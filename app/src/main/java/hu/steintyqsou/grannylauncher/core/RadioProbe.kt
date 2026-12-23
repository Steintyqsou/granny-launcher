package hu.steintyqsou.grannylauncher.core

/**
 * A rádiós kapcsolat ÉLŐ mérése — a híd életjeléből.
 *
 * A híd 10 másodpercenként küld életjelet. Ez a szonda: ha lecsukott kijelzőnél
 * elmarad, akkor nem a launcher logikájával van baj, hanem a csomag meg sem
 * érkezik (Wi-Fi energiatakarékos mód, mély alvás). Enélkül csak annyi
 * látszik, hogy „nem megy" — és nincs mit megfogni rajta.
 */
object RadioProbe {

    /**
     * Ennyi idő után mondjuk elveszettnek a kapcsolatot.
     *
     * Az életjel 10 másodpercenként jön; három kihagyott után már nem véletlen
     * csomagvesztés. Szorosabb határral egyetlen elkeveredett csomag is
     * riasztana.
     */
    const val STALE_AFTER_MS = 35_000L

    /** Eltelt ezredmásodperc, vagy null, ha még soha nem történt. */
    fun ageMs(lastMs: Long, nowMs: Long): Long? {
        if (lastMs <= 0L) return null
        return (nowMs - lastMs).coerceAtLeast(0L)
    }

    /** Él-e a kapcsolat a hídhoz? */
    fun isAlive(lastHeartbeatMs: Long, nowMs: Long): Boolean {
        val age = ageMs(lastHeartbeatMs, nowMs) ?: return false
        return age <= STALE_AFTER_MS
    }
}
