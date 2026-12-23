package hu.steintyqsou.grannylauncher.core

/**
 * Csevegések: kivel van üzenetváltás.
 *
 * Egy csevegés a MÁSIK FÉL köré épül, nem az üzenetek köré — és a másik felet a
 * telefonszáma azonosítja, nem a leírt alakja. A "+36 30 123 4567" és a
 * "06301234567" ugyanaz az ember; nyers cím szerint csoportosítva két külön
 * beszélgetés lenne belőle, ugyanazzal a névvel, és a nagyi nem értené, melyikbe
 * írjon.
 */
data class Conversation(
    /** A partner azonosítója — összevetésre való, nem kiírásra. */
    val key: String,
    /** A név, ha ismerjük; egyébként a szám. */
    val title: String,
    /** A tényleges cím, amire válaszolni lehet. */
    val address: String,
    val lastMessage: Message,
    val messageCount: Int,
    val unreadCount: Int,
) {
    val hasUnread: Boolean get() = unreadCount > 0
}

object Conversations {

    /**
     * @param messages minden üzenet, iránytól függetlenül
     * @param isUnread melyik számít olvasatlannak
     */
    fun build(messages: List<Message>, isUnread: (Message) -> Boolean = { false }): List<Conversation> =
        messages
            .filter { it.address.isNotBlank() }
            .groupBy { PhoneNumbers.matchKey(it.address).ifEmpty { it.address.trim() } }
            .map { (key, csoport) ->
                // A LEGUJABB uzenet adja a cimet es az idot. Idobelyeg szerint
                // rendezunk, nem a kiirt cimke szerint: a "júl. 21." szovegkent
                // a "17:05" moge kerulne.
                val ujabb = csoport.maxByOrNull { it.timestamp } ?: csoport.first()
                Conversation(
                    key = key,
                    // A bejovo uzenet hozza a nevet; a kimeno "from" mezoje a
                    // cimzett, ami szinten jo - de a nevet a bejovo ismeri jobban.
                    title = csoport.firstOrNull { !it.outgoing && it.from != it.address }?.from
                        ?: ujabb.from.ifBlank { ujabb.address },
                    address = ujabb.address,
                    lastMessage = ujabb,
                    messageCount = csoport.size,
                    unreadCount = csoport.count(isUnread),
                )
            }
            .sortedByDescending { it.lastMessage.timestamp }

    /** Egy csevegés üzenetei, legrégebbitől a legújabbig — ahogy elolvasni jó. */
    fun messagesOf(messages: List<Message>, key: String): List<Message> =
        messages
            .filter { PhoneNumbers.matchKey(it.address).ifEmpty { it.address.trim() } == key }
            .sortedBy { it.timestamp }
}
