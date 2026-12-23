package hu.steintyqsou.grannylauncher.core.alert

import org.json.JSONObject

/**
 * A Telegram Bot API válaszainak értelmezése a beállításhoz.
 *
 * - `getMe`: él-e a token, és mi a bot neve;
 * - `getUpdates`: kik írtak a botnak — így a chat ID-t nem kell kézzel
 *   kikeresni: a gondozó ír egyet a botnak, és a listából kiválasztható.
 */
object TelegramParse {

    data class Chat(val id: String, val label: String)

    /** A bot felhasználóneve (`@...`), vagy null, ha a token rossz. */
    fun botName(json: String): String? = runCatching {
        val o = JSONObject(json)
        if (!o.optBoolean("ok")) return null
        val r = o.getJSONObject("result")
        r.optString("username").takeIf { it.isNotBlank() }?.let { "@$it" } ?: r.optString("first_name")
    }.getOrNull()

    /** A botnak írt csevegések, ismétlés nélkül, a legutóbbi elöl. */
    fun chats(json: String): List<Chat> = runCatching {
        val o = JSONObject(json)
        if (!o.optBoolean("ok")) return emptyList()
        val updates = o.getJSONArray("result")
        val seen = LinkedHashMap<String, Chat>()
        for (i in updates.length() - 1 downTo 0) {
            val u = updates.optJSONObject(i) ?: continue
            val holder = sequenceOf("message", "edited_message", "channel_post", "my_chat_member")
                .mapNotNull { u.optJSONObject(it) }
                .firstOrNull() ?: continue
            val chat = holder.optJSONObject("chat") ?: continue
            val id = chat.opt("id")?.toString() ?: continue
            if (id in seen) continue
            val name = listOf(chat.optString("first_name"), chat.optString("last_name"))
                .filter { it.isNotBlank() }.joinToString(" ")
                .ifBlank { chat.optString("title") }
            val user = chat.optString("username").takeIf { it.isNotBlank() }?.let { " (@$it)" }.orEmpty()
            seen[id] = Chat(id, (name.ifBlank { id }) + user)
        }
        seen.values.toList()
    }.getOrDefault(emptyList())
}
