package hu.steintyqsou.grannylauncher.sms

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.MmsPdu
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.max

/**
 * MMS küldése és letöltése.
 *
 * A hálózati részt (az MMS-központ elérését a mobilhálózaton) a rendszer
 * végzi — mi csak a csomagot adjuk át egy fájlban, illetve a letöltöttet
 * olvassuk vissza. A fájlokat [FileProvider] osztja meg a rendszer MMS-
 * szolgáltatásával; a hozzáférést a rendszer maga adja meg neki.
 */
object Mms {

    private const val TAG = "Mms"
    private const val AUTHORITY_SUFFIX = ".mmsfiles"

    /** Ha a szolgáltató nem mondja meg, ennyi fér egy MMS-be. */
    private const val DEFAULT_MAX_BYTES = 300 * 1024

    /** A fejlécek és a szöveg helye a méretkorlátból. */
    private const val OVERHEAD_BYTES = 10 * 1024

    internal const val EXTRA_FILE = "fajl"
    internal const val EXTRA_ADDRESS = "cim"
    internal const val EXTRA_TEXT = "szoveg"
    internal const val EXTRA_IMAGE = "kep"
    internal const val EXTRA_TRANSACTION = "tranzakcio"

    private fun dir(context: Context) = File(context.cacheDir, "mms").apply { mkdirs() }

    private fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, file)

    @Suppress("DEPRECATION")
    private fun smsManager(context: Context): SmsManager =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }

    private fun resultIntent(context: Context, receiver: Class<*>, extras: Intent.() -> Unit): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(
            context,
            (System.nanoTime() and 0x7FFFFFFF).toInt(),
            Intent(context, receiver).apply(extras),
            flags,
        )
    }

    // ------------------------------------------------------------------ kuldes

    /**
     * Kép (és opcionálisan szöveg) küldése. Háttérszálról hívandó: a kép
     * átméretezése eltart egy darabig.
     *
     * @param orientation a kép elforgatása fokban (a galéria adja meg) — enélkül
     *   az álló fotó fektetve menne át
     * @return igaz, ha a rendszer átvette; az eredményt a [SentReceiver] kapja
     */
    fun send(context: Context, address: String, text: String, image: Uri, orientation: Int): Boolean =
        runCatching {
            val manager = smsManager(context)
            val limit = runCatching {
                manager.carrierConfigValues.getInt(SmsManager.MMS_CONFIG_MAX_MESSAGE_SIZE, DEFAULT_MAX_BYTES)
            }.getOrDefault(DEFAULT_MAX_BYTES).takeIf { it > OVERHEAD_BYTES * 2 } ?: DEFAULT_MAX_BYTES
            // Ha a galeria nem tudja a forgatast, a kep sajat EXIF-jebol olvassuk:
            // a cimzetthez a kep pixelei jutnak at, a forgatasi jelzes nem.
            val rotation = if (orientation != 0) orientation
                           else hu.steintyqsou.grannylauncher.ui.ImageLoader.exifRotation(context, image)
            val jpeg = compress(context, image, rotation, limit - OVERHEAD_BYTES)
                ?: return false

            val tid = "T" + java.lang.Long.toHexString(System.currentTimeMillis())
            val pdu = MmsPdu.encodeSendReq(tid, address, jpeg, text = text)
            val pduFile = File(dir(context), "kuld-$tid.pdu").apply { writeBytes(pdu) }
            val imageFile = File(dir(context), "kuld-$tid.jpg").apply { writeBytes(jpeg) }

            manager.sendMultimediaMessage(
                context,
                uriFor(context, pduFile),
                null,
                null,
                resultIntent(context, SentReceiver::class.java) {
                    putExtra(EXTRA_FILE, pduFile.absolutePath)
                    putExtra(EXTRA_IMAGE, imageFile.absolutePath)
                    putExtra(EXTRA_ADDRESS, address)
                    putExtra(EXTRA_TEXT, text)
                },
            )
            true
        }.onFailure { Log.w(TAG, "az MMS nem indult el", it) }.getOrDefault(false)

    /**
     * A kép JPEG-ként, a szolgáltató méretkorlátja alatt. Előbb a minőséget
     * csökkentjük, utána a felbontást — egy telefonos fotó 4-5 MB, az MMS-be
     * jellemzően 300 KB fér.
     */
    private fun compress(context: Context, uri: Uri, orientation: Int, maxBytes: Int): ByteArray? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var side = 1280
        repeat(4) {
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= side) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null
            val ready = scaleAndRotate(decoded, side, orientation)
            for (quality in intArrayOf(85, 70, 55, 40)) {
                val out = ByteArrayOutputStream()
                ready.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (out.size() <= maxBytes) {
                    ready.recycle()
                    return out.toByteArray()
                }
            }
            ready.recycle()
            side = side * 3 / 4
        }
        return null
    }

    private fun scaleAndRotate(bitmap: Bitmap, side: Int, orientation: Int): Bitmap {
        val scale = minOf(1f, side.toFloat() / max(bitmap.width, bitmap.height))
        if (scale >= 1f && orientation % 360 == 0) return bitmap
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(orientation.toFloat())
        }
        val result = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (result !== bitmap) bitmap.recycle()
        return result
    }

    /** A küldés eredménye: siker esetén az MMS bekerül az elküldöttek közé. */
    class SentReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // A kodot a goAsync ELOTT kell kiolvasni: utana a fogado mar 0-t adna.
            val code = resultCode
            val ok = code == Activity.RESULT_OK
            val pending = goAsync()
            thread {
                try {
                    val address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
                    val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
                    val image = intent.getStringExtra(EXTRA_IMAGE)?.let(::File)
                    if (ok) {
                        if (DefaultSms.isDefault(context)) {
                            SmsStore.insertSentMms(context, address, image?.readBytes(), text)
                        }
                        toast(context, R.string.messages_image_sent)
                    } else {
                        Log.w(TAG, "az MMS nem ment el, kód: $code")
                        MessageNotifier.notifyProblem(context, context.getString(R.string.messages_image_failed))
                    }
                    intent.getStringExtra(EXTRA_FILE)?.let { File(it).delete() }
                    image?.delete()
                } finally {
                    pending.finish()
                }
            }
        }
    }

    // --------------------------------------------------------------- letoltes

    /**
     * Beérkező MMS-értesítés (`WAP_PUSH_DELIVER`). Ebben még nincs benne a kép,
     * csak az, hogy honnan tölthető le — a letöltést a rendszertől kérjük.
     */
    class PushReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != android.provider.Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) return
            val data = intent.getByteArrayExtra("data") ?: return
            val notification = MmsPdu.decode(data)
            if (notification == null || notification.messageType != MmsPdu.TYPE_NOTIFICATION_IND ||
                notification.contentLocation.isBlank()
            ) {
                Log.w(TAG, "nem értelmezhető MMS-értesítés")
                return
            }
            download(context, notification)
        }
    }

    private fun download(context: Context, notification: MmsPdu.Pdu) {
        runCatching {
            val file = File(dir(context), "le-${System.currentTimeMillis()}.pdu")
            smsManager(context).downloadMultimediaMessage(
                context,
                notification.contentLocation,
                uriFor(context, file),
                null,
                resultIntent(context, DownloadedReceiver::class.java) {
                    putExtra(EXTRA_FILE, file.absolutePath)
                    putExtra(EXTRA_ADDRESS, notification.from)
                    putExtra(EXTRA_TRANSACTION, notification.transactionId)
                },
            )
        }.onFailure {
            Log.w(TAG, "az MMS letöltése nem indult el", it)
            MessageNotifier.notifyProblem(context, context.getString(R.string.messages_mms_download_failed))
        }
    }

    /** A letöltött MMS: mentés, értesítés, és visszaigazolás a szolgáltatónak. */
    class DownloadedReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // A kodot a goAsync ELOTT kell kiolvasni: utana a fogado mar 0-t adna.
            val code = resultCode
            val ok = code == Activity.RESULT_OK
            val pending = goAsync()
            thread {
                try {
                    val file = intent.getStringExtra(EXTRA_FILE)?.let(::File)
                    val from = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
                    val pdu = file?.takeIf { ok && it.exists() }?.readBytes()?.let(MmsPdu::decode)
                    if (pdu == null || pdu.messageType != MmsPdu.TYPE_RETRIEVE_CONF) {
                        Log.w(TAG, "az MMS letöltése nem sikerült, kód: $code")
                        MessageNotifier.notifyProblem(
                            context,
                            context.getString(R.string.messages_mms_download_failed),
                        )
                    } else {
                        SmsStore.insertIncomingMms(context, pdu, from)
                        MessageNotifier.notifyIncoming(
                            context,
                            pdu.from.ifBlank { from },
                            pdu.text.ifBlank { context.getString(R.string.messages_photo) },
                        )
                        acknowledge(context, intent.getStringExtra(EXTRA_TRANSACTION).orEmpty())
                    }
                    file?.delete()
                } finally {
                    pending.finish()
                }
            }
        }
    }

    /**
     * „Letöltve" — enélkül egyes szolgáltatók újra és újra elküldik az
     * értesítést, és ugyanaz a kép többször jelenne meg.
     */
    private fun acknowledge(context: Context, transactionId: String) {
        if (transactionId.isBlank()) return
        runCatching {
            val file = File(dir(context), "nyugta-${System.currentTimeMillis()}.pdu")
                .apply { writeBytes(MmsPdu.encodeNotifyResp(transactionId)) }
            smsManager(context).sendMultimediaMessage(context, uriFor(context, file), null, null, null)
        }.onFailure { Log.w(TAG, "a visszaigazolás nem ment el", it) }
    }

    private fun toast(context: Context, res: Int) {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            Toast.makeText(context.applicationContext, res, Toast.LENGTH_LONG).show()
        }
    }
}
