package hu.steintyqsou.grannylauncher.core

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

/**
 * MMS-csomagok (PDU) összerakása és szétszedése — az OMA MMS Encapsulation
 * szabvány annyi része, amennyi egy kép és egy szöveg küldéséhez-fogadásához kell.
 *
 * Miért saját? Az Androidnak van PDU-kezelője, de rejtett (`com.google.android.mms`),
 * alkalmazásból nem érhető el. A küldést és a letöltést a rendszer végzi
 * (`SmsManager`), de a csomag tartalma a MI dolgunk: alapértelmezett SMS-appként
 * a rendszer a kapott MMS-t nem is menti el helyettünk.
 *
 * Tiszta Kotlin, Android nélkül — a hibák itt némák lennének (a kép üresen
 * jönne át, vagy a szolgáltató csendben eldobná), ezért tesztelhetőnek kell lennie.
 */
object MmsPdu {

    // Uzenettipusok (X-Mms-Message-Type)
    const val TYPE_SEND_REQ = 0x80
    const val TYPE_NOTIFICATION_IND = 0x82
    const val TYPE_NOTIFYRESP_IND = 0x83
    const val TYPE_RETRIEVE_CONF = 0x84

    // Fejlec-mezok (a legfelso bit mar be van allitva)
    private const val H_CONTENT_LOCATION = 0x83
    private const val H_CONTENT_TYPE = 0x84
    private const val H_DATE = 0x85
    private const val H_FROM = 0x89
    private const val H_MESSAGE_CLASS = 0x8A
    private const val H_MESSAGE_TYPE = 0x8C
    private const val H_MMS_VERSION = 0x8D
    private const val H_STATUS = 0x95
    private const val H_SUBJECT = 0x96
    private const val H_TO = 0x97
    private const val H_TRANSACTION_ID = 0x98

    /** A resz-fejlecben a Content-Location (WSP 0x0E). */
    private const val PART_CONTENT_LOCATION = 0x8E

    private const val VERSION_1_2 = 0x92
    private const val CLASS_PERSONAL = 0x80
    private const val STATUS_RETRIEVED = 0x81
    private const val ADDRESS_PRESENT = 0x80
    private const val INSERT_ADDRESS = 0x81
    private const val PARAM_CHARSET = 0x81
    private const val CHARSET_UTF8 = 106

    const val MULTIPART_MIXED = "application/vnd.wap.multipart.mixed"

    /** WSP jól ismert tartalomtípusai — csak amire szükség van. */
    private val WELL_KNOWN = mapOf(
        0x00 to "*/*",
        0x01 to "text/*",
        0x02 to "text/html",
        0x03 to "text/plain",
        0x07 to "text/x-vCard",
        0x0C to "multipart/mixed",
        0x0F to "multipart/alternative",
        0x1C to "image/*",
        0x1D to "image/gif",
        0x1E to "image/jpeg",
        0x1F to "image/tiff",
        0x20 to "image/png",
        0x21 to "image/vnd.wap.wbmp",
        0x23 to MULTIPART_MIXED,
        0x26 to "application/vnd.wap.multipart.alternative",
        0x33 to "application/vnd.wap.multipart.related",
    )
    private val WELL_KNOWN_CODE = WELL_KNOWN.entries.associate { (k, v) -> v to k }

    data class Part(
        val contentType: String,
        val data: ByteArray,
        val charset: Int = CHARSET_UTF8,
        val name: String = "",
    ) {
        val isText: Boolean get() = contentType.equals("text/plain", ignoreCase = true)
        val isImage: Boolean get() = contentType.startsWith("image/", ignoreCase = true)

        fun text(): String = String(data, charsetOf(charset))

        override fun equals(other: Any?) = other is Part && contentType == other.contentType &&
            data.contentEquals(other.data) && charset == other.charset && name == other.name
        override fun hashCode() = contentType.hashCode() * 31 + data.contentHashCode()
    }

    data class Pdu(
        val messageType: Int,
        val transactionId: String = "",
        val from: String = "",
        val to: List<String> = emptyList(),
        val contentLocation: String = "",
        /** Másodpercben, ahogy a csomagban áll; 0, ha nincs. */
        val dateSeconds: Long = 0,
        val subject: String = "",
        val contentType: String = "",
        val parts: List<Part> = emptyList(),
    ) {
        val text: String get() = parts.filter { it.isText }.joinToString("\n") { it.text() }.trim()
        val images: List<Part> get() = parts.filter { it.isImage }
    }

    // ------------------------------------------------------------------ kodolas

    /**
     * Küldendő MMS (m-send-req): egy kép és opcionálisan szöveg, egy címzettnek.
     *
     * A feladó „insert-address-token": a saját számunkat a szolgáltató tölti be.
     * A szöveg UTF-8 — enélkül az ékezetek („Szia, mama!") kérdőjelekké válnak.
     */
    fun encodeSendReq(
        transactionId: String,
        to: String,
        image: ByteArray?,
        imageType: String = "image/jpeg",
        text: String = "",
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(H_MESSAGE_TYPE); out.write(TYPE_SEND_REQ)
        out.write(H_TRANSACTION_ID); writeText(out, transactionId)
        out.write(H_MMS_VERSION); out.write(VERSION_1_2)
        out.write(H_FROM); out.write(1); out.write(INSERT_ADDRESS)
        out.write(H_TO); writeText(out, toAddress(to))
        out.write(H_MESSAGE_CLASS); out.write(CLASS_PERSONAL)
        // A Content-Type az UTOLSO fejlec: utana mar a test jon.
        out.write(H_CONTENT_TYPE); out.write(0x80 or WELL_KNOWN_CODE.getValue(MULTIPART_MIXED))

        val parts = buildList {
            if (image != null) add(Part(imageType, image, name = "image" + extensionOf(imageType)))
            if (text.isNotBlank()) add(Part("text/plain", text.toByteArray(Charsets.UTF_8), name = "text.txt"))
        }
        writeUintvar(out, parts.size)
        for (part in parts) {
            val headers = ByteArrayOutputStream()
            writeContentType(headers, part)
            headers.write(PART_CONTENT_LOCATION); writeText(headers, part.name)
            val h = headers.toByteArray()
            writeUintvar(out, h.size)
            writeUintvar(out, part.data.size)
            out.write(h)
            out.write(part.data)
        }
        return out.toByteArray()
    }

    /** Visszaigazolás a letöltés után (m-notifyresp-ind, „letöltve"). */
    fun encodeNotifyResp(transactionId: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(H_MESSAGE_TYPE); out.write(TYPE_NOTIFYRESP_IND)
        out.write(H_TRANSACTION_ID); writeText(out, transactionId)
        out.write(H_MMS_VERSION); out.write(VERSION_1_2)
        out.write(H_STATUS); out.write(STATUS_RETRIEVED)
        return out.toByteArray()
    }

    /** Telefonszám a szabvány alakjában: csak `+` és számjegy, `/TYPE=PLMN` utótaggal. */
    fun toAddress(number: String): String {
        val clean = number.filter { it.isDigit() || it == '+' }
        return "$clean/TYPE=PLMN"
    }

    private fun extensionOf(type: String) = when (type.lowercase()) {
        "image/png" -> ".png"
        "image/gif" -> ".gif"
        else -> ".jpg"
    }

    private fun writeContentType(out: ByteArrayOutputStream, part: Part) {
        val body = ByteArrayOutputStream()
        val code = WELL_KNOWN_CODE[part.contentType.lowercase()]
        if (code != null) body.write(0x80 or code) else writeText(body, part.contentType)
        if (part.isText) {
            body.write(PARAM_CHARSET); body.write(0x80 or CHARSET_UTF8)
        }
        // Nev-parameter (0x85): nehany telefon ebbol talalja ki a fajlnevet.
        body.write(0x85); writeText(body, part.name)
        val bytes = body.toByteArray()
        writeValueLength(out, bytes.size)
        out.write(bytes)
    }

    private fun writeText(out: ByteArrayOutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        // Ha a szoveg 0x80 feletti bajttal kezdodne, idezojel kell ele - kulonben
        // a fogado rovid egesz szamnak olvasna.
        if (bytes.isNotEmpty() && (bytes[0].toInt() and 0xFF) >= 0x80) out.write(0x7F)
        out.write(bytes)
        out.write(0)
    }

    private fun writeValueLength(out: ByteArrayOutputStream, length: Int) {
        if (length < 31) {
            out.write(length)
        } else {
            out.write(31)
            writeUintvar(out, length)
        }
    }

    internal fun writeUintvar(out: ByteArrayOutputStream, value: Int) {
        require(value >= 0)
        val groups = ArrayList<Int>()
        var v = value
        do {
            groups.add(v and 0x7F)
            v = v ushr 7
        } while (v != 0)
        for (i in groups.indices.reversed()) {
            out.write(if (i == 0) groups[i] else groups[i] or 0x80)
        }
    }

    // --------------------------------------------------------------- dekodolas

    /**
     * Egy beérkezett csomag szétszedése: értesítés (hol tölthető le) vagy a
     * letöltött üzenet maga. Hibás csomagra `null` — kivétel nélkül, mert a
     * szolgáltatótól bármi jöhet.
     */
    fun decode(bytes: ByteArray): Pdu? = runCatching { Reader(bytes).pdu() }.getOrNull()

    private class Reader(val b: ByteArray) {
        var pos = 0

        fun u8(): Int = b[pos++].toInt() and 0xFF
        fun peek(): Int = b[pos].toInt() and 0xFF

        fun uintvar(): Int {
            var value = 0
            repeat(5) {
                val c = u8()
                value = (value shl 7) or (c and 0x7F)
                if (c and 0x80 == 0) return value
            }
            error("tul hosszu uintvar")
        }

        fun text(): String {
            if (peek() == 0x7F) pos++
            val start = pos
            while (b[pos].toInt() != 0) pos++
            val s = String(b, start, pos - start, Charsets.UTF_8)
            pos++
            return s.removeSurrounding("\"")
        }

        /** Egy érték hossza a következő bájt alapján (a [pos] utána az adatnál áll). */
        fun valueLength(): Int {
            val c = u8()
            return if (c == 31) uintvar() else c
        }

        /** Egy fejlécérték átugrása a szabvány általános szabálya szerint. */
        fun skipValue() {
            val c = peek()
            when {
                c >= 0x80 -> pos++
                c <= 30 -> pos += 1 + c
                c == 31 -> { pos++; pos += uintvar() }
                else -> text()
            }
        }

        fun integer(): Long {
            val c = peek()
            if (c >= 0x80) { pos++; return (c and 0x7F).toLong() }
            val len = u8()
            var v = 0L
            repeat(len) { v = (v shl 8) or u8().toLong() }
            return v
        }

        /** Kódolt szöveg: sima szöveg, vagy hossz + karakterkészlet + szöveg. */
        fun encodedString(): String {
            val c = peek()
            if (c > 31) return text()
            val len = valueLength()
            val end = pos + len
            val charset = integer().toInt()
            val start = pos
            var stop = start
            while (stop < end && b[stop].toInt() != 0) stop++
            val s = String(b, start, stop - start, charsetOf(charset))
            pos = end
            return s
        }

        fun address(): String {
            val len = valueLength()
            val end = pos + len
            val token = u8()
            val value = if (token == ADDRESS_PRESENT && pos < end) encodedString() else ""
            pos = end
            return cleanAddress(value)
        }

        /** Tartalomtípus és a karakterkészlet-paraméter. */
        fun contentType(): Pair<String, Int> {
            val c = peek()
            if (c >= 0x80) { pos++; return mediaName(c and 0x7F) to CHARSET_UTF8 }
            if (c > 31) return text() to CHARSET_UTF8
            val len = valueLength()
            val end = pos + len
            val media = when {
                peek() >= 0x80 -> mediaName(u8() and 0x7F)
                peek() > 31 -> text()
                else -> mediaName(integer().toInt())
            }
            var charset = CHARSET_UTF8
            while (pos < end) {
                val param = peek()
                if (param == PARAM_CHARSET) {
                    pos++
                    charset = integer().toInt()
                } else if (param >= 0x80) {
                    pos++
                    skipValue()
                } else {
                    text()                                  // parameter neve
                    if (pos < end) skipValue()
                }
            }
            pos = end
            return media to charset
        }

        fun pdu(): Pdu {
            var type = -1
            var tid = ""
            var from = ""
            val to = mutableListOf<String>()
            var location = ""
            var date = 0L
            var subject = ""
            var contentType = ""
            var parts = emptyList<Part>()

            while (pos < b.size) {
                val field = u8()
                when (field) {
                    H_MESSAGE_TYPE -> type = u8()
                    H_TRANSACTION_ID -> tid = text()
                    H_FROM -> from = address()
                    H_TO -> to += cleanAddress(encodedString())
                    H_CONTENT_LOCATION -> location = text()
                    H_DATE -> date = integer()
                    H_SUBJECT -> subject = encodedString()
                    H_CONTENT_TYPE -> {
                        contentType = contentType().first
                        // A Content-Type utan a test kovetkezik.
                        if (contentType.contains("multipart", ignoreCase = true)) parts = multipart()
                        break
                    }
                    else -> if (field >= 0x80) skipValue() else error("ismeretlen fejlec: $field")
                }
            }
            require(type >= 0) { "nincs uzenettipus" }
            return Pdu(type, tid, from, to, location, date, subject, contentType, parts)
        }

        fun multipart(): List<Part> {
            val count = uintvar()
            return List(count) {
                val headersLen = uintvar()
                val dataLen = uintvar()
                val headersEnd = pos + headersLen
                val (type, charset) = contentType()
                var name = ""
                while (pos < headersEnd) {
                    val h = u8()
                    if (h == PART_CONTENT_LOCATION) name = text()
                    else if (h >= 0x80) skipValue()
                    else { pos--; text(); if (pos < headersEnd) skipValue() }
                }
                pos = headersEnd
                require(pos + dataLen <= b.size) { "csonka resz" }
                val data = b.copyOfRange(pos, pos + dataLen)
                pos += dataLen
                Part(type, data, charset, name)
            }
        }

        fun mediaName(code: Int) = WELL_KNOWN[code] ?: "application/octet-stream"
    }

    /** `+36301234567/TYPE=PLMN` → `+36301234567`. */
    fun cleanAddress(raw: String): String = raw.substringBefore("/TYPE=").trim()

    fun charsetOf(code: Int): Charset = when (code) {
        3 -> Charsets.US_ASCII
        4 -> Charsets.ISO_8859_1
        1000 -> Charsets.UTF_16BE
        1015 -> Charsets.UTF_16
        else -> Charsets.UTF_8
    }
}
