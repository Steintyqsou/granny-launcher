package hu.steintyqsou.grannylauncher.telephony

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.core.CallDirection
import hu.steintyqsou.grannylauncher.core.CallEntry
import hu.steintyqsou.grannylauncher.core.Contact
import hu.steintyqsou.grannylauncher.core.MissedCallDebt
import hu.steintyqsou.grannylauncher.core.Message
import hu.steintyqsou.grannylauncher.core.MessageDirection
import hu.steintyqsou.grannylauncher.core.PhoneNumbers
import hu.steintyqsou.grannylauncher.core.RelativeTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.TimeZone

/**
 * A készüléken tárolt névjegyek, híváslista és üzenetek olvasása.
 *
 * Mind a három tartalomszolgáltatót lemezről olvassuk, ezért minden lekérdezés
 * IO szálon fut. A fő szálon hívva a képernyő nyitáskor egyszerűen megáll —
 * kivétel nélkül, csak "lassú".
 *
 * Engedély híján ÜRES listát adunk vissza, nem dobunk: a launchernek attól még
 * működnie kell, hogy a nagyi épp nem adott meg valamit.
 */
class PhoneRepository(private val context: Context) {

    private val zone: TimeZone get() = TimeZone.getDefault()

    /** A launcher nyelve: az idocimkek (Tegnap / Yesterday) ezen jonnek. */
    private val lang get() = hu.steintyqsou.grannylauncher.data.LauncherPreferences(context).appLanguage()

    suspend fun contacts(): List<Contact> = withContext(Dispatchers.IO) {
        // Egy nevhez tobb szam is tartozhat; a nevjegyzekben egyszer akarjuk latni.
        phoneContacts(selection = null).distinctBy { it.name }
    }

    /**
     * Kedvencek: a rendszerben csillagozott névjegyek. Így a családtagok a
     * megszokott névjegy-alkalmazásban vehetők fel, nem kell külön listát
     * karbantartani a launcherben.
     */
    suspend fun favorites(): List<Contact> = withContext(Dispatchers.IO) {
        phoneContacts(selection = "${ContactsContract.CommonDataKinds.Phone.STARRED} = 1")
            .distinctBy { it.name }
    }

    private fun phoneContacts(selection: String?): List<Contact> {
        if (!granted(Manifest.permission.READ_CONTACTS)) return emptyList()
        return query(
            uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.STARRED,
            ),
            selection = selection,
            sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE LOCALIZED ASC",
        ) { c ->
            val name = c.getString(0)?.trim().orEmpty()
            val number = c.getString(1)?.trim().orEmpty()
            if (name.isEmpty() || number.isEmpty()) null
            else Contact(name, number, id = c.getLong(2), starred = c.getInt(3) != 0)
        }
    }

    suspend fun callLog(limit: Int = 60): List<CallEntry> = withContext(Dispatchers.IO) {
        if (!granted(Manifest.permission.READ_CALL_LOG)) return@withContext emptyList()
        val now = System.currentTimeMillis()
        // A rendszer CACHED_NAME mezoje ezen a keszuleken ures marad, ezert a
        // nevet MI oldjuk fel a nevjegyekbol - kulonben a nagyi csak szamokat
        // latna a naploban, es nem tudna, ki kereste.
        val nevek = nameByNumber()

        val sorok = query(
            uri = CallLog.Calls.CONTENT_URI,
            projection = arrayOf(
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
            ),
            sortOrder = "${CallLog.Calls.DATE} DESC LIMIT $limit",
        ) { c ->
            val number = c.getString(1)?.trim().orEmpty()
            val name = c.getString(0)?.trim()?.takeIf { it.isNotEmpty() }
                ?: nevek[PhoneNumbers.matchKey(number)]
                ?: number
            val type = c.getInt(2)
            val date = c.getLong(3)
            if (number.isEmpty()) return@query null
            val missed = type == CallLog.Calls.MISSED_TYPE || type == CallLog.Calls.REJECTED_TYPE
            CallEntry(
                name = name,
                number = number,
                // A MISSED es a REJECTED is "nem fogadott" a nagyi szemszogebol,
                // a BLOCKED viszont nem jelenik meg elintezendokent.
                direction = if (type == CallLog.Calls.OUTGOING_TYPE) CallDirection.OUTGOING
                            else CallDirection.INCOMING,
                missed = type == CallLog.Calls.MISSED_TYPE || type == CallLog.Calls.REJECTED_TYPE,
                timeLabel = RelativeTime.label(date, now, zone, lang),
                timestamp = date,
                unseen = missed,
            ) to (!missed && c.getLong(4) > 0)
        }

        // Piros marad, amig ugyanazzal a szammal nem volt UTANA valodi
        // beszelgetes (barki hivta a masikat). A rendszer NEW jelzoje nem jo:
        // azt egy ertesites elhuzasa is torli, a sikeres visszahivas pedig nem.
        val tartozik = MissedCallDebt.owed(
            sorok.map { (e, beszeltek) -> MissedCallDebt.LogCall(e.number, e.timestamp, e.missed, beszeltek) }
        )
        sorok.mapIndexed { i, (e, _) -> e.copy(unseen = tartozik[i]) }
    }

    /**
     * A nem fogadott hívások megjelölése látottként.
     *
     * A rendszer híváslistájába írni csak az alapértelmezett telefon-alkalmazás
     * tud — mi az vagyunk. Enélkül a piros pötty visszahívás után sem tűnne el.
     *
     * @param number ha megadott, csak ennek a hívónak a bejegyzéseit jelöli
     */
    suspend fun markMissedSeen(number: String? = null): Unit = withContext(Dispatchers.IO) {
        if (!granted(Manifest.permission.WRITE_CALL_LOG)) return@withContext

        val values = ContentValues().apply {
            put(CallLog.Calls.NEW, 0)
            put(CallLog.Calls.IS_READ, 1)
        }
        val selection = StringBuilder("${CallLog.Calls.NEW} = 1")
        val args = mutableListOf<String>()
        if (!number.isNullOrBlank()) {
            // A szam tobbfele alakban allhat a naploban; a vegzodesre szurunk,
            // es ugyanazzal a szaballyal, amit mindenhol mashol hasznalunk.
            selection.append(" AND ${CallLog.Calls.NUMBER} LIKE ?")
            args += "%${PhoneNumbers.matchKey(number)}"
        }

        runCatching {
            context.contentResolver.update(
                CallLog.Calls.CONTENT_URI,
                values,
                selection.toString(),
                args.toTypedArray(),
            )
        }.onFailure { Log.w(TAG, "a híváslista nem jelölhető látottnak", it) }
    }

    suspend fun inbox(limit: Int = 100): List<Message> = withContext(Dispatchers.IO) {
        merged(
            readSms(Telephony.Sms.Inbox.CONTENT_URI, MessageDirection.INCOMING, limit),
            readMms(Telephony.Mms.Inbox.CONTENT_URI, MessageDirection.INCOMING, limit),
            limit,
        )
    }

    /**
     * Az ELKÜLDÖTT üzenetek. A csevegésekhez kell: egy beszélgetés a két irány
     * együtt, különben a nagyi csak azt látná, amit kapott, azt nem, amit írt.
     */
    suspend fun sent(limit: Int = 100): List<Message> = withContext(Dispatchers.IO) {
        merged(
            readSms(Telephony.Sms.Sent.CONTENT_URI, MessageDirection.OUTGOING, limit),
            readMms(Telephony.Mms.Sent.CONTENT_URI, MessageDirection.OUTGOING, limit),
            limit,
        )
    }

    /** SMS és MMS egy listában, a legújabb elöl. */
    private fun merged(sms: List<Message>, mms: List<Message>, limit: Int): List<Message> =
        (sms + mms).sortedByDescending { it.timestamp }.take(limit)

    private fun readSms(uri: android.net.Uri, direction: MessageDirection, limit: Int): List<Message> {
        if (!granted(Manifest.permission.READ_SMS)) return emptyList()
        val now = System.currentTimeMillis()
        val nevek = nameByNumber()

        return query(
            uri = uri,
            projection = arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms._ID,
            ),
            sortOrder = "${Telephony.Sms.DATE} DESC LIMIT $limit",
        ) { c ->
            val address = c.getString(0)?.trim().orEmpty()
            val body = c.getString(1).orEmpty()
            val date = c.getLong(2)
            if (address.isEmpty()) return@query null
            Message(
                from = nevek[PhoneNumbers.matchKey(address)] ?: address,
                address = address,
                timeLabel = RelativeTime.label(date, now, zone, lang),
                text = body,
                timestamp = date,
                direction = direction,
                uri = "content://sms/${c.getLong(3)}",
            )
        }
    }

    /**
     * Képes üzenetek (MMS). Az üzenet három helyen van: a fejléc, a címek és a
     * részek külön táblában — a szöveg és a kép a részek között.
     *
     * Az MMS dátuma MÁSODPERCBEN van, az SMS-é ezredmásodpercben: átváltás
     * nélkül minden kép 1970-be kerülne, a csevegés legaljára.
     */
    private fun readMms(uri: android.net.Uri, direction: MessageDirection, limit: Int): List<Message> {
        if (!granted(Manifest.permission.READ_SMS)) return emptyList()
        val now = System.currentTimeMillis()
        val nevek = nameByNumber()
        // Bejovonel a felado (137), kimenonel a cimzett (151) a masik fel.
        val addressType = if (direction == MessageDirection.INCOMING) 137 else 151

        return query(
            uri = uri,
            projection = arrayOf(Telephony.Mms._ID, Telephony.Mms.DATE),
            sortOrder = "${Telephony.Mms.DATE} DESC LIMIT $limit",
        ) { c ->
            val id = c.getLong(0)
            val date = c.getLong(1) * 1000
            val address = mmsAddress(id, addressType)
            if (address.isEmpty()) return@query null
            val (text, image) = mmsContent(id)
            Message(
                from = nevek[PhoneNumbers.matchKey(address)] ?: address,
                address = address,
                timeLabel = RelativeTime.label(date, now, zone, lang),
                text = text,
                timestamp = date,
                direction = direction,
                uri = "content://mms/$id",
                imageUri = image,
            )
        }
    }

    private fun mmsAddress(id: Long, type: Int): String =
        query(
            uri = android.net.Uri.parse("content://mms/$id/addr"),
            projection = arrayOf(Telephony.Mms.Addr.ADDRESS),
            selection = "${Telephony.Mms.Addr.TYPE} = $type",
        ) { c -> c.getString(0)?.trim()?.takeIf { it.isNotEmpty() && it != "insert-address-token" } }
            .firstOrNull()
            .orEmpty()

    /** Egy MMS szövege és (első) képe. */
    private fun mmsContent(id: Long): Pair<String, String?> {
        val text = StringBuilder()
        var image: String? = null
        query(
            uri = android.net.Uri.parse("content://mms/part"),
            projection = arrayOf(Telephony.Mms.Part._ID, Telephony.Mms.Part.CONTENT_TYPE, Telephony.Mms.Part.TEXT),
            selection = "${Telephony.Mms.Part.MSG_ID} = $id",
        ) { c ->
            val partId = c.getLong(0)
            val type = c.getString(1).orEmpty().lowercase()
            when {
                type == "text/plain" -> {
                    val value = c.getString(2) ?: readPartText(partId)
                    if (value.isNotBlank()) {
                        if (text.isNotEmpty()) text.append('\n')
                        text.append(value.trim())
                    }
                }
                type.startsWith("image/") && image == null -> image = "content://mms/part/$partId"
            }
            Unit
        }
        return text.toString() to image
    }

    private fun readPartText(partId: Long): String = runCatching {
        context.contentResolver.openInputStream(android.net.Uri.parse("content://mms/part/$partId"))
            ?.use { String(it.readBytes(), Charsets.UTF_8) }
    }.getOrNull().orEmpty()

    /** Melyik SMS-ek és MMS-ek vannak a rendszerben olvasatlanként megjelölve. */
    suspend fun unreadKeys(): Set<String> = withContext(Dispatchers.IO) {
        if (!granted(Manifest.permission.READ_SMS)) return@withContext emptySet()
        val sms = query(
            uri = Telephony.Sms.Inbox.CONTENT_URI,
            projection = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.DATE),
            selection = "${Telephony.Sms.READ} = 0",
            sortOrder = "${Telephony.Sms.DATE} DESC LIMIT 200",
        ) { c -> "${c.getString(0)?.trim().orEmpty()}|${c.getLong(1)}" }
        // Az MMS kulcsa ugyanugy cim|ezredmasodperc, mint a [Message.key].
        val mms = query(
            uri = Telephony.Mms.Inbox.CONTENT_URI,
            projection = arrayOf(Telephony.Mms._ID, Telephony.Mms.DATE),
            selection = "${Telephony.Mms.READ} = 0",
            sortOrder = "${Telephony.Mms.DATE} DESC LIMIT 50",
        ) { c -> "${mmsAddress(c.getLong(0), 137)}|${c.getLong(1) * 1000}" }
        (sms + mms).toSet()
    }
    private fun nameByNumber(): Map<String, String> {
        if (!granted(Manifest.permission.READ_CONTACTS)) return emptyMap()
        return query(
            uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ),
        ) { c ->
            val number = PhoneNumbers.matchKey(c.getString(0).orEmpty())
            val name = c.getString(1)?.trim().orEmpty()
            if (number.isEmpty() || name.isEmpty()) null else number to name
        }.toMap()
    }


    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun <T : Any> query(
        uri: android.net.Uri,
        projection: Array<String>,
        selection: String? = null,
        sortOrder: String? = null,
        map: (Cursor) -> T?,
    ): List<T> = runCatching {
        context.contentResolver.query(uri, projection, selection, null, sortOrder)?.use { c ->
            buildList { while (c.moveToNext()) map(c)?.let(::add) }
        } ?: emptyList()
    }.onFailure { Log.w(TAG, "a lekérdezés elhasalt: $uri", it) }
        .getOrDefault(emptyList())

    private companion object {
        const val TAG = "PhoneRepository"
    }
}
