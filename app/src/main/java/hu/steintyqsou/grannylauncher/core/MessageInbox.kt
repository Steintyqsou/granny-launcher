package hu.steintyqsou.grannylauncher.core

/**
 * Mi számít olvasatlannak.
 *
 * A rendszer SMS-adatbázisába írni csak az alapértelmezett üzenetküldő app tud,
 * ezért az „elolvastam" tényt a launcher SAJÁT maga jegyzi meg. Az olvasatlan
 * tehát az, ami a rendszer szerint is olvasatlan, ÉS itt sem nyitottuk még meg.
 *
 * A kettő metszete kell, nem az egyik: csak a rendszerre hagyatkozva az elolvasott
 * üzenet örökre ott maradna a listában, csak a sajátunkra hagyatkozva pedig a
 * másik alkalmazásban elolvasott üzenet jelenne meg újnak.
 */
object MessageInbox {

    fun unread(
        all: List<Message>,
        systemUnreadKeys: Set<String>,
        locallyReadKeys: Set<String>,
    ): List<Message> = all.filter { it.key in systemUnreadKeys && it.key !in locallyReadKeys }

    fun unreadCount(
        all: List<Message>,
        systemUnreadKeys: Set<String>,
        locallyReadKeys: Set<String>,
    ): Int = unread(all, systemUnreadKeys, locallyReadKeys).size

    fun isUnread(
        message: Message,
        systemUnreadKeys: Set<String>,
        locallyReadKeys: Set<String>,
    ): Boolean = message.key in systemUnreadKeys && message.key !in locallyReadKeys
}
