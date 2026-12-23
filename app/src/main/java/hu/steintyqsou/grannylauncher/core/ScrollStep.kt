package hu.steintyqsou.grannylauncher.core

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A listák mellett álló ▲/▼ gombok léptéke.
 *
 * Két külön mozgás, mert két külön szándék: egy koppintás KICSIT visz — épp
 * annyit, hogy a következő sor előbukkanjon, és a szem ne veszítse el a helyét.
 * A nyomva tartás folyamatosan gördít.
 */
object ScrollStep {

    /** Egy koppintás ekkora hányadát viszi a látható magasságnak. */
    const val TAP_FRACTION = 0.22f

    /** Ennél kevesebbet ne mozduljon, különben nem látszik, hogy történt valami. */
    const val MIN_TAP_PX = 48

    /** Ennél többet ne ugorjon egy koppintásra, hiába nagy a képernyő. */
    const val MAX_TAP_PX = 220

    /** Nyomva tartáskor ennyi képpontot mozdul képkockánként. */
    const val HOLD_PX_PER_FRAME = 4

    /** Ennyi ideig kell nyomva tartani, mielőtt a folyamatos gördítés indul. */
    const val HOLD_DELAY_MS = 260L

    /**
     * Ennél hosszabb nyomás után az elengedés már nem koppintás: nem lép még egyet.
     * Különben a nyomva tartással pontosan odagördített sor elengedéskor
     * továbbugrott, és a nagyi elvesztette, amit keresett.
     */
    const val TAP_MAX_MS = 300L

    /** Lépjen-e még egyet a gomb elengedésekor, ennyi ideig tartó nyomás után. */
    fun stepsOnRelease(pressedMs: Long): Boolean = pressedMs in 0 until TAP_MAX_MS

    fun tapDistance(visibleHeightPx: Int): Int {
        if (visibleHeightPx <= 0) return MIN_TAP_PX
        val arany = (visibleHeightPx * TAP_FRACTION).roundToInt()
        return arany.coerceIn(MIN_TAP_PX, MAX_TAP_PX)
    }

    /** A görgetés nem futhat túl a lista két végén. */
    fun clampOffset(offset: Int, contentHeightPx: Int, visibleHeightPx: Int): Int {
        val maxOffset = max(0, contentHeightPx - visibleHeightPx)
        return offset.coerceIn(0, maxOffset)
    }
}
