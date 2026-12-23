package hu.steintyqsou.grannylauncher.sms

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import android.util.Log
import hu.steintyqsou.grannylauncher.core.MmsPdu

/**
 * Az üzenetek írása a rendszer SMS/MMS-tárába.
 *
 * Alapértelmezett SMS-appként ez a MI dolgunk: a rendszer sem a beérkezőt, sem
 * az elküldöttet nem menti el helyettünk. Ha itt valami kimarad, az üzenet
 * nyomtalanul elvész — a telefon egyetlen üzenetküldője ugyanis mi vagyunk.
 */
object SmsStore {

    private const val TAG = "SmsStore"

    /** MMS-cím típusa: feladó / címzett (PduHeaders.FROM / TO). */
    private const val ADDR_FROM = 137
    private const val ADDR_TO = 151
    private const val CHARSET_UTF8 = 106
    private const val MMS_VERSION_1_2 = 18

    fun insertIncomingSms(
        context: Context,
        address: String,
        body: String,
        dateSent: Long,
        subscriptionId: Int,
    ): Uri? = insert(context, Telephony.Sms.Inbox.CONTENT_URI, ContentValues().apply {
        put(Telephony.Sms.ADDRESS, address)
        put(Telephony.Sms.BODY, body)
        put(Telephony.Sms.DATE, System.currentTimeMillis())
        put(Telephony.Sms.DATE_SENT, dateSent)
        put(Telephony.Sms.READ, 0)
        put(Telephony.Sms.SEEN, 0)
        if (subscriptionId >= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
        }
    })

    fun insertSentSms(context: Context, address: String, body: String): Uri? =
        insert(context, Telephony.Sms.Sent.CONTENT_URI, ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, System.currentTimeMillis())
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
        })

    /** Olvasottnak jelöl egy SMS-t vagy MMS-t a rendszerben is (`content://sms/…`, `content://mms/…`). */
    fun markRead(context: Context, uri: String) {
        if (uri.isBlank()) return
        runCatching {
            context.contentResolver.update(
                Uri.parse(uri),
                ContentValues().apply {
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.SEEN, 1)
                },
                null,
                null,
            )
        }.onFailure { Log.w(TAG, "nem jelölhető olvasottnak: $uri", it) }
    }

    /** Egy letöltött MMS mentése a beérkezettek közé. */
    fun insertIncomingMms(context: Context, pdu: MmsPdu.Pdu, fallbackFrom: String): Uri? {
        val from = pdu.from.ifBlank { fallbackFrom }
        val date = if (pdu.dateSeconds > 0) pdu.dateSeconds else System.currentTimeMillis() / 1000
        return insertMms(
            context = context,
            box = Telephony.Mms.Inbox.CONTENT_URI,
            messageType = MmsPdu.TYPE_RETRIEVE_CONF,
            address = from,
            addressType = ADDR_FROM,
            dateSeconds = date,
            read = false,
            transactionId = pdu.transactionId,
            parts = pdu.parts,
        )
    }

    /** Egy elküldött MMS mentése az elküldöttek közé. */
    fun insertSentMms(context: Context, to: String, image: ByteArray?, text: String): Uri? {
        val parts = buildList {
            if (image != null) add(MmsPdu.Part("image/jpeg", image, name = "image.jpg"))
            if (text.isNotBlank()) add(MmsPdu.Part("text/plain", text.toByteArray(), name = "text.txt"))
        }
        return insertMms(
            context = context,
            box = Telephony.Mms.Sent.CONTENT_URI,
            messageType = MmsPdu.TYPE_SEND_REQ,
            address = to,
            addressType = ADDR_TO,
            dateSeconds = System.currentTimeMillis() / 1000,
            read = true,
            transactionId = "",
            parts = parts,
        )
    }

    private fun insertMms(
        context: Context,
        box: Uri,
        messageType: Int,
        address: String,
        addressType: Int,
        dateSeconds: Long,
        read: Boolean,
        transactionId: String,
        parts: List<MmsPdu.Part>,
    ): Uri? = runCatching {
        val resolver = context.contentResolver
        val threadId = Telephony.Threads.getOrCreateThreadId(context, address)
        val messageUri = resolver.insert(box, ContentValues().apply {
            put(Telephony.Mms.THREAD_ID, threadId)
            put(Telephony.Mms.DATE, dateSeconds)
            put(Telephony.Mms.DATE_SENT, dateSeconds)
            put(Telephony.Mms.READ, if (read) 1 else 0)
            put(Telephony.Mms.SEEN, if (read) 1 else 0)
            put(Telephony.Mms.MESSAGE_TYPE, messageType)
            put(Telephony.Mms.MMS_VERSION, MMS_VERSION_1_2)
            put(Telephony.Mms.CONTENT_TYPE, MmsPdu.MULTIPART_MIXED)
            if (transactionId.isNotEmpty()) put(Telephony.Mms.TRANSACTION_ID, transactionId)
        }) ?: return null
        val id = messageUri.lastPathSegment ?: return null

        resolver.insert(Uri.parse("content://mms/$id/addr"), ContentValues().apply {
            put(Telephony.Mms.Addr.ADDRESS, address)
            put(Telephony.Mms.Addr.TYPE, addressType)
            put(Telephony.Mms.Addr.CHARSET, CHARSET_UTF8)
        })

        val partsUri = Uri.parse("content://mms/$id/part")
        parts.forEachIndexed { index, part ->
            if (!part.isText && !part.isImage) return@forEachIndexed   // SMIL es tarsai
            val values = ContentValues().apply {
                put(Telephony.Mms.Part.MSG_ID, id)
                put(Telephony.Mms.Part.CONTENT_TYPE, part.contentType)
                put(Telephony.Mms.Part.CONTENT_ID, "<part$index>")
                put(Telephony.Mms.Part.CONTENT_LOCATION, part.name.ifBlank { "part$index" })
                if (part.isText) {
                    put(Telephony.Mms.Part.CHARSET, CHARSET_UTF8)
                    put(Telephony.Mms.Part.TEXT, part.text())
                }
            }
            val partUri = resolver.insert(partsUri, values)
            // A kep a tar sajat fajljaba megy: a reszt beszuras utan irjuk ki.
            if (part.isImage && partUri != null) {
                resolver.openOutputStream(partUri)?.use { it.write(part.data) }
            }
        }
        messageUri
    }.onFailure { Log.w(TAG, "az MMS nem menthető", it) }.getOrNull()

    private fun insert(context: Context, uri: Uri, values: ContentValues): Uri? =
        runCatching { context.contentResolver.insert(uri, values) }
            .onFailure { Log.w(TAG, "nem menthető: $uri", it) }
            .getOrNull()
}
