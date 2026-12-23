package hu.steintyqsou.grannylauncher.ui

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

/** Egy kép vagy videó a telefonon. */
data class MediaItem(
    val id: Long,
    val isVideo: Boolean,
    /** Elforgatás fokban (képnél); videónál 0. */
    val orientation: Int,
    val dateAdded: Long,
) {
    val uri: Uri
        get() = ContentUris.withAppendedId(
            if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            id,
        )
}

/** A telefon képei és videói, a legújabb elöl. Háttérszálról hívandó. */
object MediaQuery {

    @Suppress("DEPRECATION")
    fun images(context: Context): List<MediaItem> = runCatching {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.ImageColumns.ORIENTATION,
                MediaStore.Images.Media.DATE_ADDED,
            ),
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC",
        )?.use { c ->
            buildList { while (c.moveToNext()) add(MediaItem(c.getLong(0), false, c.getInt(1), c.getLong(2))) }
        }.orEmpty()
    }.getOrDefault(emptyList())

    fun videos(context: Context): List<MediaItem> = runCatching {
        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DATE_ADDED),
            null,
            null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { c ->
            buildList { while (c.moveToNext()) add(MediaItem(c.getLong(0), true, 0, c.getLong(1))) }
        }.orEmpty()
    }.getOrDefault(emptyList())

    /** Képek és videók együtt, időrendben — ahogy egy galériában. */
    fun all(context: Context): List<MediaItem> =
        (images(context) + videos(context)).sortedByDescending { it.dateAdded }
}
