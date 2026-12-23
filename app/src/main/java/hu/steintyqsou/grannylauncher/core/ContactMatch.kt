package hu.steintyqsou.grannylauncher.core

import java.util.Locale

/**
 * Megvan-e már ez az ember a névjegyek között — a névjegykezelő ebből tudja,
 * hogy a beírt névhez a számot is ki kell tölteni.
 *
 * A beírt név a saját billentyűzetről jön, tehát nagybetűs lehet ("GIPSZ
 * JAKAB"), és dupla szóköz is kerülhet bele. A kis-nagybetű váltás magyar
 * szabály szerint megy: török beállítás mellett az `"I".lowercase()` `"ı"` lenne,
 * és a "Kiss István" soha nem egyezne.
 */
object ContactMatch {

    private val HU: Locale = Locale.forLanguageTag("hu")

    fun key(name: String): String =
        name.trim().split(Regex("\\s+")).joinToString(" ").lowercase(HU)

    fun byName(contacts: List<Contact>, typed: String): Contact? {
        val wanted = key(typed)
        if (wanted.isEmpty()) return null
        return contacts.firstOrNull { key(it.name) == wanted }
    }
}
