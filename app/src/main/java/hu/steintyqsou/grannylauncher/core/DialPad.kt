package hu.steintyqsou.grannylauncher.core

/** A tárcsázó állapota. Tisztán érték-alapú, hogy önteszt fedje. */
object DialPad {

    const val MAX_DIGITS = 14

    val KEYS: List<String> =
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")

    private val LETTERS = mapOf(
        "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL",
        "6" to "MNO", "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
    )

    fun lettersFor(key: String): String = LETTERS[key].orEmpty()

    /** A hosszkorlát felett a további számjegy ELVÉSZ — némán, ezért teszteljük. */
    fun press(current: String, key: String): String =
        (current + key).take(MAX_DIGITS)

    fun backspace(current: String): String = current.dropLast(1)

    /**
     * A kijelző betűmérete a hossz szerint zsugorodik, hogy a szám ne csússzon ki.
     * A határok a designból jönnek.
     */
    fun displayTextSizeSp(length: Int): Int = when {
        length <= 9 -> 46
        length <= 12 -> 38
        length <= 15 -> 32
        else -> 26
    }
}
