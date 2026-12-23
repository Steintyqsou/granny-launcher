package hu.steintyqsou.grannylauncher.core

/**
 * Mi álljon a hívásképernyő két sorában.
 *
 * A szabály: NÉV vagy SZÁM — sosem kétszer ugyanaz, és sosem két „ismeretlen".
 * Ha a névjegyekben megvan a hívó, a nagy sorban a neve áll, alatta a száma.
 * Ha nincs meg, a nagy sorban maga a szám áll, és nincs alsó sor — a szám alá
 * még egyszer odaírni a számot csak zaj.
 */
object CallerLabel {

    data class Lines(val title: String, val subtitle: String)

    fun of(
        number: String,
        contacts: List<Contact>,
        unknownLabel: String,
        networkName: String = "",
    ): Lines {
        val trimmed = number.trim()
        val fromNetwork = networkName.trim()

        if (trimmed.isEmpty()) {
            // A rendszer nem minden keszuleken adja ki a hivo szamat. Ha a
            // halozat legalabb nevet kuldott, az tobbet er, mint az "ismeretlen".
            return if (fromNetwork.isEmpty()) Lines(unknownLabel, "") else Lines(fromNetwork, "")
        }

        // A sajat nevjegy eros a halozat nevenel: a nagyi azt a nevet ismeri,
        // amit o irt be.
        val name = contacts.firstOrNull { PhoneNumbers.sameNumber(it.number, trimmed) }?.name
            ?.takeIf { it.isNotBlank() }
            ?: fromNetwork.takeIf { it.isNotEmpty() }

        return if (name == null) Lines(trimmed, "") else Lines(name, trimmed)
    }
}
