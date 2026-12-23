package hu.steintyqsou.grannylauncher.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Mit csináljon a launcher egy rádiós gomb megnyomására. */
enum class RemoteActionKind {
    /** Egy megadott szám hívása. */
    SPEED_DIAL,

    /** Segítségkérés: az SOS-szám hívása, kihangosítva. */
    SOS,

    /**
     * Előre megírt üzenet küldése: SMS-ben egy vagy több számra, Telegramon egy
     * vagy több chatre, és/vagy MQTT-n. (A név a régi mentések miatt maradt SMS.)
     */
    SMS,

    /** A csengő hívás fogadása. */
    ANSWER,

    /** A folyamatban lévő hívás bontása. */
    HANGUP,

    /** Egy alkalmazás megnyitása ([RemoteAction.packageName]). */
    OPEN_APP,
}

/**
 * Egy rádiós gombhoz rendelt művelet.
 *
 * A [number]/[name]/[text] csak azoknál a fajtáknál számít, amelyeknek kell:
 * a gyorshívónak szám, az SMS-nek szám és szöveg, az appnak a csomagja (és a
 * neve, a [name]-ben). A többi önmagában teljes.
 */
data class RemoteAction(
    val kind: RemoteActionKind,
    val number: String = "",
    val name: String = "",
    val text: String = "",
    val packageName: String = "",
    val activityName: String = "",
    /** Üzenet: SMS-címzettek. */
    val numbers: List<String> = emptyList(),
    /** Üzenet: Telegram chat ID-k (a riasztások bot tokenjével megy). */
    val telegramChats: List<String> = emptyList(),
    /** Üzenet: MQTT-re is (a riasztások MQTT-beállításával). */
    val mqtt: Boolean = false,
) {
    /** Van-e legalább egy címzett. */
    val hasRecipients: Boolean get() = numbers.isNotEmpty() || telegramChats.isNotEmpty() || mqtt

    /**
     * Elvégezhető-e? Hiányos művelet MENTÉSE a legrosszabb: a gomb ott van a
     * listában, a nagyi megnyomja, és nem történik semmi.
     */
    val isComplete: Boolean
        get() = when (kind) {
            RemoteActionKind.SPEED_DIAL -> number.isNotBlank()
            RemoteActionKind.SMS -> text.isNotBlank() && hasRecipients
            RemoteActionKind.OPEN_APP -> packageName.isNotBlank()
            RemoteActionKind.SOS, RemoteActionKind.ANSWER, RemoteActionKind.HANGUP -> true
        }
}

/**
 * Kell-e kihangosítás a rádiós gombra indított művelethez?
 *
 * A rádiós gombot AKKOR nyomják meg, amikor a telefon nincs kézben: nyakban
 * lógó jeladó, asztalon felejtett készülék, elesés. Kihangosítás nélkül a hívás
 * létrejönne, és a másik fél hiába beszélne — ez a fajta hiba nem is látszik,
 * csak annyi, hogy „nem hallottuk egymást".
 *
 * Ezért a rádiós hívás és a rádiós fogadás MINDIG kihangosít, függetlenül az
 * automatikus kihangosítás beállításától: azt a képernyőről indított hívásokra
 * lehet ki-be kapcsolni, itt viszont nincs, aki a füléhez emelje a telefont.
 */
object RemoteSpeaker {

    fun required(kind: RemoteActionKind): Boolean = when (kind) {
        RemoteActionKind.SPEED_DIAL, RemoteActionKind.SOS, RemoteActionKind.ANSWER -> true
        // Az SMS-hez nincs hang; a bontas utan pedig nincs mit kihangositani.
        RemoteActionKind.SMS, RemoteActionKind.HANGUP, RemoteActionKind.OPEN_APP -> false
    }
}

/** Egy rádiókód és a hozzá rendelt művelet. */
data class RemoteBinding(val code: Long, val action: RemoteAction)

/**
 * A kód → művelet hozzárendelések tárolása és keresése.
 *
 * JSON-ban tároljuk, mert az SMS szövege bármit tartalmazhat — elválasztó
 * karakterrel (`|`) egy pontosvessző a szövegben némán kettévágná a
 * hozzárendelést, és a gomb más számra küldene üzenetet.
 */
object RemoteBindings {

    fun find(bindings: List<RemoteBinding>, code: Long): RemoteBinding? =
        bindings.firstOrNull { it.code == code }

    /** Beszúrás vagy felülírás. Egy kódhoz EGY művelet tartozhat. */
    fun upsert(bindings: List<RemoteBinding>, binding: RemoteBinding): List<RemoteBinding> =
        bindings.filterNot { it.code == binding.code } + binding

    fun remove(bindings: List<RemoteBinding>, code: Long): List<RemoteBinding> =
        bindings.filterNot { it.code == code }

    /** A rádiós gombok által megnyitott appok: ezeket az őrző nem dobhatja vissza. */
    fun appPackages(bindings: List<RemoteBinding>): Set<String> =
        bindings.filter { it.action.kind == RemoteActionKind.OPEN_APP }
            .mapTo(mutableSetOf()) { it.action.packageName }

    fun encode(bindings: List<RemoteBinding>): String {
        val array = JSONArray()
        for (binding in bindings) {
            array.put(
                JSONObject()
                    .put("code", binding.code)
                    .put("kind", binding.action.kind.name)
                    .put("number", binding.action.number)
                    .put("name", binding.action.name)
                    .put("text", binding.action.text)
                    .put("app", binding.action.packageName)
                    .put("activity", binding.action.activityName)
                    .put("numbers", JSONArray(binding.action.numbers))
                    .put("chats", JSONArray(binding.action.telegramChats))
                    .put("mqtt", binding.action.mqtt)
            )
        }
        return array.toString()
    }

    /**
     * Visszaolvasás. A sérült vagy ismeretlen bejegyzést KIHAGYJUK, a többit
     * megtartjuk: egy elrontott sor miatt nem veszhet el az összes gomb.
     */
    private fun strings(array: JSONArray?): List<String> =
        if (array == null) emptyList()
        else (0 until array.length()).map { array.optString(it).trim() }.filter { it.isNotEmpty() }.distinct()

    fun decode(stored: String?): List<RemoteBinding> {
        if (stored.isNullOrBlank()) return emptyList()
        val array = try {
            JSONArray(stored)
        } catch (e: JSONException) {
            return emptyList()
        }
        val result = mutableListOf<RemoteBinding>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val code = item.optLong("code", -1)
            if (code <= 0) continue
            val kind = runCatching {
                RemoteActionKind.valueOf(item.optString("kind"))
            }.getOrNull() ?: continue
            val action = RemoteAction(
                kind = kind,
                number = item.optString("number"),
                name = item.optString("name"),
                text = item.optString("text"),
                packageName = item.optString("app"),
                activityName = item.optString("activity"),
                numbers = strings(item.optJSONArray("numbers")),
                telegramChats = strings(item.optJSONArray("chats")),
                mqtt = item.optBoolean("mqtt", false),
            ).let {
                // Regi mentes: az SMS-nek egy szama volt, a number mezoben.
                if (it.kind == RemoteActionKind.SMS && it.numbers.isEmpty() && it.number.isNotBlank()) {
                    it.copy(numbers = listOf(it.number), number = "")
                } else {
                    it
                }
            }
            // A hianyos muvelet ugyanolyan rossz, mint a serult sor: a gomb
            // letezne, es nem csinalna semmit.
            if (!action.isComplete) continue
            result += RemoteBinding(code, action)
        }
        return result
    }
}
