package hu.steintyqsou.grannylauncher.core

/**
 * A zárképernyő sorrendje: bal alsó 1 → jobb alsó 2 → jobb felső 3.
 *
 * A megnyomott sarok eltűnik, és csak a soron következő visz előrébb. Rossz
 * sarokra a sorrend VISSZAÁLL az elejére — enélkül a zár nem védene semmitől:
 * elég lenne a három sarkot körbenyomkodni, és előbb-utóbb kinyílna.
 */
enum class LockCorner {
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    TOP_RIGHT,
}

object LockSequence {

    /** A sorrend, ahogy meg kell nyomni őket. A számuk a listabeli helyük. */
    val ORDER: List<LockCorner> = listOf(
        LockCorner.BOTTOM_LEFT,
        LockCorner.BOTTOM_RIGHT,
        LockCorner.TOP_RIGHT,
    )

    /** A sarokba írt szám: 1-től indul, nem 0-tól. */
    fun labelOf(corner: LockCorner): Int = ORDER.indexOf(corner) + 1

    data class State(val step: Int = 0) {
        val unlocked: Boolean get() = step >= ORDER.size

        /** Melyik sarkok látszanak még. */
        val visible: List<LockCorner> get() = ORDER.drop(step)

        fun isVisible(corner: LockCorner): Boolean = corner in visible
    }

    fun press(state: State, corner: LockCorner): State = when {
        state.unlocked -> state

        // Mar eltunt sarokra nem lehet nyomni; ha megis (elkesett erintes),
        // az nem viheti vissza a sorrendet.
        !state.isVisible(corner) -> state

        corner == ORDER[state.step] -> State(state.step + 1)

        // Rossz sarok: kezdjuk elolrol, minden sarok visszajon.
        else -> State(0)
    }
}
