package hu.steintyqsou.grannylauncher.telephony

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import android.util.Log
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.core.PhoneNumbers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A névjegyek írása — a rendszer névjegyzékébe, nem egy saját listába.
 *
 * Így ugyanazt látja a launcher, a gyári Névjegyek app és a Google-fiók: amit
 * itt elmentenek, az ott is megvan, és fordítva. A kedvenc ugyanígy a rendszer
 * csillaga ([Contacts.STARRED][ContactsContract.Contacts.STARRED]).
 *
 * Minden művelet IO szálon fut, és `false`-t ad hibánál — engedély híján is,
 * dobás nélkül.
 */
class ContactWriter(private val context: Context) {

    private val resolver get() = context.contentResolver

    /**
     * Mentés: `id == 0` esetén új névjegy, különben a meglévő módosítása.
     *
     * @param originalNumber a szám, amit a kezelő a szerkesztés elején látott —
     *   több szám közül ezt cseréljük, a többihez nem nyúlunk
     */
    suspend fun save(
        id: Long,
        originalNumber: String,
        name: String,
        number: String,
        starred: Boolean,
    ): Boolean = write("mentés") {
        if (id == 0L) insert(name, number, starred) else update(id, originalNumber, name, number, starred)
    }

    suspend fun setStarred(id: Long, starred: Boolean): Boolean = write("csillag") {
        markStarred(id, starred)
    }

    /** A névjegy TELJES törlése, minden számával — ahogy a Névjegyek app is teszi. */
    suspend fun delete(id: Long): Boolean = write("törlés") {
        resolver.delete(ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id), null, null) > 0
    }

    private suspend fun write(what: String, block: () -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (!granted()) return@withContext false
            runCatching(block)
                .onFailure { Log.w(TAG, "a névjegy $what elhasalt", it) }
                .getOrDefault(false)
        }

    private fun insert(name: String, number: String, starred: Boolean): Boolean {
        val (accountType, accountName) = preferredAccount()
        val ops = arrayListOf(
            ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                .withValue(RawContacts.ACCOUNT_TYPE, accountType)
                .withValue(RawContacts.ACCOUNT_NAME, accountName)
                .withValue(RawContacts.STARRED, if (starred) 1 else 0)
                .build(),
            ContentProviderOperation.newInsert(Data.CONTENT_URI)
                .withValueBackReference(Data.RAW_CONTACT_ID, 0)
                .withValue(Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                .withValue(StructuredName.DISPLAY_NAME, name)
                .build(),
            ContentProviderOperation.newInsert(Data.CONTENT_URI)
                .withValueBackReference(Data.RAW_CONTACT_ID, 0)
                .withValue(Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE)
                .withValue(Phone.NUMBER, number)
                .withValue(Phone.TYPE, Phone.TYPE_MOBILE)
                .build(),
        )
        return resolver.applyBatch(ContactsContract.AUTHORITY, ops).isNotEmpty()
    }

    private fun update(
        id: Long,
        originalNumber: String,
        name: String,
        number: String,
        starred: Boolean,
    ): Boolean {
        val raws = rawContactIds(id)
        if (raws.isEmpty()) return false
        val inRaws = "${Data.RAW_CONTACT_ID} IN (${raws.joinToString(",")})"

        // A nev MINDEN nyers nevjegyen: a megjelenitett nevet a rendszer barmelyikbol
        // veheti, es egy kimaradt Google-masolat visszahozna a regi nevet.
        //
        // Csak a DISPLAY_NAME megy at: a szolgaltato ebbol maga bontja ki a
        // vezetek- es keresztnevet. A reszeket mi nem toroljuk - azzal a "Danit"
        // -> "Juhasz Dani" csere utan a regi keresztnev ott maradna.
        val nameValues = ContentValues().apply { put(StructuredName.DISPLAY_NAME, name) }
        val renamed = resolver.update(
            Data.CONTENT_URI,
            nameValues,
            "$inRaws AND ${Data.MIMETYPE} = ?",
            arrayOf(StructuredName.CONTENT_ITEM_TYPE),
        )
        if (renamed == 0) {
            resolver.insert(Data.CONTENT_URI, ContentValues(nameValues).apply {
                put(Data.RAW_CONTACT_ID, raws.first())
                put(Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
            })
        }

        val phoneRow = phoneRowFor(inRaws, originalNumber)
        when {
            phoneRow == null -> resolver.insert(Data.CONTENT_URI, ContentValues().apply {
                put(Data.RAW_CONTACT_ID, raws.first())
                put(Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE)
                put(Phone.NUMBER, number)
                put(Phone.TYPE, Phone.TYPE_MOBILE)
            })
            phoneRow.second != number -> resolver.update(
                ContentUris.withAppendedId(Data.CONTENT_URI, phoneRow.first),
                ContentValues().apply { put(Phone.NUMBER, number) },
                null,
                null,
            )
        }

        markStarred(id, starred)
        return true
    }

    private fun markStarred(id: Long, starred: Boolean): Boolean =
        resolver.update(
            ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id),
            ContentValues().apply { put(ContactsContract.Contacts.STARRED, if (starred) 1 else 0) },
            null,
            null,
        ) > 0

    private fun rawContactIds(contactId: Long): List<Long> =
        resolver.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts._ID),
            "${RawContacts.CONTACT_ID} = ? AND ${RawContacts.DELETED} = 0",
            arrayOf(contactId.toString()),
            null,
        )?.use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }.orEmpty()

    /**
     * Melyik telefonszám-sort írjuk át: azt, amit a kezelő látott. Ha az már
     * nincs meg (közben máshol átírták), az elsőt — új sort nem nyitunk, mert
     * a régi szám akkor is ott maradna a névjegyen.
     */
    private fun phoneRowFor(inRaws: String, originalNumber: String): Pair<Long, String>? {
        val rows = resolver.query(
            Data.CONTENT_URI,
            arrayOf(Data._ID, Phone.NUMBER),
            "$inRaws AND ${Data.MIMETYPE} = ?",
            arrayOf(Phone.CONTENT_ITEM_TYPE),
            null,
        )?.use { c ->
            buildList { while (c.moveToNext()) add(c.getLong(0) to c.getString(1).orEmpty()) }
        }.orEmpty()
        return rows.firstOrNull { PhoneNumbers.sameNumber(it.second, originalNumber) }
            ?: rows.firstOrNull()
    }

    /**
     * Hova kerüljön az új névjegy: oda, ahol a többi is van.
     *
     * Fiók nélkül mentve csak a készüléken élne, és a Google-fiókos telefonon a
     * család nem látná a gépén. A legtöbb névjegyet tartó fiók a nyerő — ez
     * fiók-jogosultság (`GET_ACCOUNTS`) nélkül is kideríthető. A SIM-kártyás
     * névjegyeket kihagyjuk: oda név + szám is csak csonkán fér.
     */
    private fun preferredAccount(): Pair<String?, String?> {
        val counts = HashMap<Pair<String?, String?>, Int>()
        resolver.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME),
            "${RawContacts.DELETED} = 0",
            null,
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val type = c.getString(0)
                if (type != null && "sim" in type.lowercase()) continue
                val key = type to c.getString(1)
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        return counts.maxByOrNull { it.value }?.key ?: (null to null)
    }

    private fun granted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "ContactWriter"
    }
}
