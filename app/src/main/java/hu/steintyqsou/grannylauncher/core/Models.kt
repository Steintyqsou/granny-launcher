package hu.steintyqsou.grannylauncher.core

data class Contact(
    val name: String,
    val number: String,
    /** A rendszer névjegy-azonosítója (`Contacts._ID`); 0, ha nincs elmentve. */
    val id: Long = 0L,
    /** Csillagozott-e — ez maga a kedvenc-jelölés, a rendszerrel közösen. */
    val starred: Boolean = false,
) {
    val initial: String get() = name.firstOrNull()?.uppercase() ?: "?"
}

/** Kedvenc: a kezdőlaphoz közeli, gyorsan hívható névjegy. */
data class Favorite(
    val name: String,
    val number: String,
    val relation: String = "",
    val autoAnswer: Boolean = false,
)

enum class CallDirection { INCOMING, OUTGOING }

data class CallEntry(
    val name: String,
    val number: String,
    val direction: CallDirection,
    val missed: Boolean,
    val timeLabel: String,
    val timestamp: Long = 0L,
    /**
     * Igaz, amíg a hívás el nem lett intézve. A jelvény ezt számolja, nem
     * magát a „nem fogadott" tényt: SIKERES visszahívás után a hívás ott marad
     * a listában, de már nem elintéznivaló. A napló megnyitása szándékosan nem
     * intéz el semmit — lásd [MissedCallDebt].
     */
    val unseen: Boolean = false,
)

/** Több, egymás utáni nem fogadott hívás ugyanattól: egy sor, darabszámmal. */
data class CallLogRow(
    val name: String,
    val number: String,
    val timeLabel: String,
    val direction: CallDirection,
    val missed: Boolean,
    val count: Int,
)

enum class MessageDirection { INCOMING, OUTGOING }

data class Message(
    val from: String,
    val address: String,
    val timeLabel: String,
    val text: String,
    val timestamp: Long = 0L,
    val direction: MessageDirection = MessageDirection.INCOMING,
    /** Az üzenet a rendszerben (`content://sms/12`, `content://mms/3`) — az olvasott-jelöléshez. */
    val uri: String = "",
    /** Képes üzenetnél (MMS) a kép helye; `null`, ha csak szöveg. */
    val imageUri: String? = null,
) {
    val hasImage: Boolean get() = imageUri != null

    val outgoing: Boolean get() = direction == MessageDirection.OUTGOING

    /** Stabil azonosító a megjelölt (olvasott, mentett) üzenetekhez. */
    val key: String get() = "$address|$timestamp"
}
