package hu.steintyqsou.grannylauncher.ui

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.widget.ImageView
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Képek betöltése háttérszálon, kis memóriagyorsítótárral.
 *
 * Külső könyvtár (Glide, Coil) helyett: két dolog kell — galéria-bélyegképek a
 * választóba, és egy MMS-kép a csevegésbe. A nézet címkéje (tag) őrzi, melyik
 * kép kell bele: görgetéskor a régi, lassan érkező kép különben a már
 * újrahasznosított sorba töltődne.
 */
object ImageLoader {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** ~1/8 a memóriának, kilobájtban. */
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    /** Galéria-bélyegkép (kép vagy videó) a MediaStore azonosítóval. */
    fun thumbnail(view: ImageView, id: Long, sizePx: Int, orientation: Int, isVideo: Boolean = false) {
        val key = "thumb:${if (isVideo) "v" else "i"}$id:$sizePx"
        load(view, key) { context ->
            val collection =
                if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val uri = ContentUris.withAppendedId(collection, id)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10-tol a rendszer mar elforgatva adja.
                context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
            } else if (isVideo) {
                @Suppress("DEPRECATION")
                MediaStore.Video.Thumbnails.getThumbnail(
                    context.contentResolver, id, MediaStore.Video.Thumbnails.MINI_KIND, null,
                )
            } else {
                @Suppress("DEPRECATION")
                val raw = MediaStore.Images.Thumbnails.getThumbnail(
                    context.contentResolver, id, MediaStore.Images.Thumbnails.MINI_KIND, null,
                )
                raw?.let { rotate(it, orientation) }
            }
        }
    }

    /** Egy elem eltávolítása a gyorsítótárból (pl. törlés után). */
    fun forget(id: Long) {
        cache.snapshot().keys.filter { it.contains("$id:") }.forEach { cache.remove(it) }
    }

    /** Egy tetszőleges kép (pl. MMS-rész) legfeljebb `maxSidePx` méretben. */
    fun image(
        view: ImageView,
        uri: String,
        maxSidePx: Int,
        orientation: Int = 0,
        onLoaded: (Bitmap) -> Unit = {},
    ) {
        load(view, "img:$uri:$maxSidePx", onLoaded) { context ->
            decodeSampled(context, Uri.parse(uri), maxSidePx, orientation)
        }
    }

    private fun load(
        view: ImageView,
        key: String,
        onLoaded: (Bitmap) -> Unit = {},
        decode: (Context) -> Bitmap?,
    ) {
        view.tag = key
        cache.get(key)?.let { view.setImageBitmap(it); onLoaded(it); return }
        view.setImageDrawable(null)
        val context = view.context.applicationContext
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) { runCatching { decode(context) }.getOrNull() }
                ?: return@launch
            cache.put(key, bitmap)
            if (view.tag == key) {
                view.setImageBitmap(bitmap)
                onLoaded(bitmap)
            }
        }
    }

    fun decodeSampled(context: Context, uri: Uri, maxSidePx: Int, orientation: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSidePx) sample *= 2
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        return rotate(bitmap, if (orientation != 0) orientation else exifRotation(context, uri))
    }

    /**
     * A kép tárolt tájolása (EXIF), fokban. A fényképezőgép a fektetve készült
     * képet nem forgatja el, csak felírja, hogyan kell állnia — ezt minden
     * megjelenítésnél nekünk kell alkalmazni (MMS-ben kapott képnél is).
     */
    fun exifRotation(context: Context, uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
    }.getOrDefault(0)

    private fun rotate(bitmap: Bitmap, orientation: Int): Bitmap {
        if (orientation % 360 == 0) return bitmap
        val matrix = Matrix().apply { postRotate(orientation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
