package hu.steintyqsou.grannylauncher.radio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import hu.steintyqsou.grannylauncher.core.RemoteAction
import hu.steintyqsou.grannylauncher.core.RemoteActionKind
import hu.steintyqsou.grannylauncher.core.RemoteSpeaker
import hu.steintyqsou.grannylauncher.data.LauncherPreferences
import hu.steintyqsou.grannylauncher.telephony.ActionRouter
import hu.steintyqsou.grannylauncher.telephony.SpeakerRequest

/**
 * A rádiós gombhoz rendelt művelet végrehajtása.
 *
 * A háttérben fut, tehát **nem támaszkodhat a képernyőre**: az egész értelme
 * az, hogy sötét képernyőnél, zsebben lévő telefonnál is működjön. Ezért megy
 * minden az [ActionRouter]-en, ami alkalmazás-környezettel is dolgozik.
 *
 * A képernyőről indított hívás késleltetése ide SZÁNDÉKOSAN nem vonatkozik: a
 * rádiós gomb pont azért van, hogy azonnal történjen valami — egy segélyhívó
 * gombnál a visszaszámlálás azt jelentené, hogy a nagyinak a telefonhoz kell
 * mennie lefújni.
 */
class RadioExecutor(
    private val context: Context,
    private val preferences: LauncherPreferences,
) {

    private val actions by lazy { ActionRouter(context) }
    private val handler = Handler(Looper.getMainLooper())

    fun run(action: RemoteAction) {
        // A muveletek egy resze (hangutvonal) fo szalat var, es a naplozas is
        // ott a legkovethetobb - a socket sajat szalon fut.
        handler.post { perform(action) }
    }

    private fun perform(action: RemoteAction) {
        Log.d(TAG, "rádiós művelet: ${action.kind}")

        // A radios gombot AKKOR nyomjak meg, amikor a telefon nincs kezben.
        // A hivas es a fogadas ezert MINDIG kihangositva megy - ezt a
        // beallitas nem kapcsolhatja ki. A kapcsolas idozitese ugyanaz, mint
        // mindenhol: a vonal letrejotte utan (AutoSpeaker), kimenonel mar a
        // kicsengestol.
        if (RemoteSpeaker.required(action.kind)) SpeakerRequest.request()
        when (action.kind) {
            RemoteActionKind.SPEED_DIAL -> actions.placeCall(action.number)

            RemoteActionKind.SOS -> {
                val number = preferences.read().sosNumber
                if (number.isBlank()) {
                    Log.w(TAG, "SOS gomb, de nincs SOS-szám")
                    return
                }
                actions.placeCall(number)
            }

            RemoteActionKind.SMS -> sendMessage(action)

            RemoteActionKind.ANSWER -> actions.answerCall()

            RemoteActionKind.HANGUP -> actions.hangUp()

            RemoteActionKind.OPEN_APP -> openApp(action)
        }
    }

    /**
     * Üzenet minden megadott címzettnek. Az SMS a telefon saját útján megy
     * (látszik az Üzenetekben); a Telegram és az MQTT a riasztások beállításával,
     * háttérszálon — a hálózati küldés nem mehet a fő szálon.
     */
    private fun sendMessage(action: RemoteAction) {
        action.numbers.forEach { actions.sendSms(it, action.text) }
        if (action.telegramChats.isEmpty() && !action.mqtt) return
        val config = preferences.alertConfig
        val clientId = preferences.mqttClientId
        Thread({
            val token = config.telegram.botToken
            if (action.telegramChats.isNotEmpty() && token.isBlank()) Log.w(TAG, "Telegram: nincs bot token")
            if (token.isNotBlank()) {
                action.telegramChats.forEach { chat ->
                    if (!hu.steintyqsou.grannylauncher.alert.TelegramSender.send(token, chat, action.text)) {
                        Log.w(TAG, "Telegram nem ment: $chat")
                    }
                }
            }
            if (action.mqtt && config.mqtt.usable) {
                val payload = org.json.JSONObject()
                    .put("event", "RADIO_MESSAGE")
                    .put("text", action.text)
                    .put("device", config.deviceName)
                    .put("time", System.currentTimeMillis())
                    .toString()
                hu.steintyqsou.grannylauncher.alert.MqttSender.send(config.mqtt, clientId, payload)
            }
        }, "radio-message").start()
    }

    /**
     * App megnyitása. Az őrző engedi (a rádiós gombok appjai a fehérlistán
     * vannak), és a rendszer is: az akadálymentesítési szolgáltatás miatt a
     * launcher a háttérből is indíthat képernyőt. Sötét kijelzőnél előbb
     * felkapcsoljuk, különben az app „láthatatlanul” nyílna meg.
     */
    private fun openApp(action: RemoteAction) {
        wakeScreen()
        hu.steintyqsou.grannylauncher.guard.AppAccess.reload(context)
        if (!hu.steintyqsou.grannylauncher.guard.AppAccess.launch(context, action.packageName, action.activityName)) {
            Log.w(TAG, "az app nem indítható: ${action.packageName}")
        }
    }

    @Suppress("DEPRECATION")
    private fun wakeScreen() {
        val power = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager ?: return
        if (power.isInteractive) return
        runCatching {
            power.newWakeLock(
                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "grannylauncher:radio-app",
            ).acquire(WAKE_MS)
        }
    }

    private companion object {
        const val TAG = "RadioExecutor"
        const val WAKE_MS = 5_000L
    }
}
