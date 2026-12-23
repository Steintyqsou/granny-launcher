package hu.steintyqsou.grannylauncher.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/**
 * Beérkező SMS — csak az alapértelmezett SMS-app kapja (`SMS_DELIVER`).
 *
 * A hosszú üzenet több darabban jön; a darabokat egy üzenetté fűzzük, különben
 * egy hosszabb mondat három külön üzenetként jelenne meg.
 */
class SmsDeliverReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)?.filterNotNull().orEmpty()
        if (parts.isEmpty()) return

        val address = parts.first().displayOriginatingAddress.orEmpty()
        val body = parts.joinToString("") { it.displayMessageBody.orEmpty() }
        val sent = parts.first().timestampMillis
        val subscription = intent.getIntExtra("subscription", -1)

        SmsStore.insertIncomingSms(context, address, body, sent, subscription)
        MessageNotifier.notifyIncoming(context, address, body)
    }
}
