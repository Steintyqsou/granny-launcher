package hu.steintyqsou.grannylauncher.core

/**
 * Lágy elválasztójel beszúrása hosszú magyar szavakba, hogy a nagy betűméret
 * mellett se lógjon ki a név a gombból.
 *
 * A szabály, amit a design használ: magánhangzó után, ha utána mássalhangzók
 * jönnek, egy mássalhangzónál a szótaghatár a mássalhangzó ELÉ kerül, kettő vagy
 * több esetén az első UTÁN. A többjegyű betű (SZ, GY, DZS…) egy egységnek számít.
 */
object Hyphenation {

    const val SOFT_HYPHEN = '­'

    private val DIGRAPHS = listOf("DZS", "CS", "DZ", "GY", "LY", "NY", "SZ", "TY", "ZS")
    private const val VOWELS = "aáeéiíoóöőuúüűAÁEÉIÍOÓÖŐUÚÜŰ"

    fun hyphenate(word: String): String {
        val units = splitToUnits(word)
        val out = StringBuilder()

        var i = 0
        while (i < units.size) {
            out.append(units[i])
            if (!isVowel(units[i])) { i++; continue }

            var j = i + 1
            var consonants = 0
            while (j < units.size && !isVowel(units[j])) { consonants++; j++ }
            if (j >= units.size || consonants == 0) { i++; continue }

            val breakAt = if (consonants == 1) i + 1 else i + 2
            for (k in i + 1 until breakAt) out.append(units[k])
            if (breakAt <= units.size - 1) out.append(SOFT_HYPHEN)
            i = breakAt
        }
        return out.toString()
    }

    /** A többjegyű betűk egy egységet alkotnak — a leghosszabb egyezés nyer. */
    fun splitToUnits(word: String): List<String> {
        val units = mutableListOf<String>()
        var i = 0
        while (i < word.length) {
            val rest = word.substring(i).uppercase()
            val digraph = DIGRAPHS.firstOrNull { rest.startsWith(it) }
            val length = digraph?.length ?: 1
            units.add(word.substring(i, minOf(i + length, word.length)))
            i += length
        }
        return units
    }

    private fun isVowel(unit: String) = unit.length == 1 && unit[0] in VOWELS
}
