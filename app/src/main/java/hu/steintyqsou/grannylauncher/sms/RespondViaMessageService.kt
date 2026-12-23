package hu.steintyqsou.grannylauncher.sms

import android.app.Service
import android.content.Intent
import android.os.IBinder
import hu.steintyqsou.grannylauncher.telephony.DeviceActions

/**
 * „Válasz üzenettel" bejövő hívás elutasításakor.
 *
 * A rendszer ezt az alapértelmezett SMS-apptól várja; nélküle a szerepet sem
 * adja meg. A cím a `smsto:` URI-ban, a szöveg az `EXTRA_TEXT`-ben jön.
 */
class RespondViaMessageService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val address = intent?.data?.schemeSpecificPart.orEmpty().substringBefore('?')
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        if (address.isNotBlank() && text.isNotBlank()) DeviceActions(this).sendSms(address, text)
        stopSelf(startId)
        return START_NOT_STICKY
    }
}
