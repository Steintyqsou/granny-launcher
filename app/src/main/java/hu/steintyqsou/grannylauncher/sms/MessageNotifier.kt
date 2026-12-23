package hu.steintyqsou.grannylauncher.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.ui.MainActivity

/**
 * Értesítés új üzenetről.
 *
 * Alapértelmezett SMS-appként ez is ránk maradt: más app nem kapja meg az
 * üzenetet, tehát hang és rezgés sem lenne. A nagyi az értesítési sávot úgysem
 * húzhatja le (védett mód) — itt a HANG a lényeg, és hogy a koppintás az
 * Üzenetekhez vigyen.
 */
object MessageNotifier {

    private const val CHANNEL_ID = "messages"
    private const val NOTIFICATION_ID = 5101

    fun notifyIncoming(context: Context, address: String, text: String) {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_OPEN_MESSAGES)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(nameOf(context, address))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        post(context, NOTIFICATION_ID, notification)
    }

    /** Hiba, amit a nagyinak is tudnia kell (pl. a kép nem ment el). */
    fun notifyProblem(context: Context, text: String) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.messages_title))
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        post(context, NOTIFICATION_ID + 1, notification)
    }

    /** Android 13-tól az értesítés engedélyhez kötött; nélküle csendben kimarad. */
    private fun post(context: Context, id: Int, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    private fun nameOf(context: Context, address: String): String = runCatching {
        context.contentResolver.query(
            Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address)),
            arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: address

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = ContextCompat.getSystemService(context, NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.messages_title),
                NotificationManager.IMPORTANCE_HIGH,
            )
        )
    }
}
