package hu.steintyqsou.grannylauncher.core

/**
 * A képválasztó rácsa: hány kép férjen egy sorba.
 *
 * Legfeljebb három — több kis kép között a nagyi nem találna rá a sajátjára.
 * Keskeny képernyőn kevesebb, mert egy kép nem lehet kisebb [MIN_CELL_DP]-nél:
 * annál kisebben már nem ismerhető fel, mi van rajta.
 */
object ImageGrid {

    const val MAX_COLUMNS = 3
    const val MIN_CELL_DP = 90

    fun columns(availableWidthDp: Int): Int =
        (availableWidthDp / MIN_CELL_DP).coerceIn(1, MAX_COLUMNS)
}
