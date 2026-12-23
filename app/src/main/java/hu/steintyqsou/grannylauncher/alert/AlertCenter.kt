package hu.steintyqsou.grannylauncher.alert

import android.content.Context
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.core.AppLanguage
import hu.steintyqsou.grannylauncher.core.alert.AlertConfig
import hu.steintyqsou.grannylauncher.core.alert.AlertDelivery
import hu.steintyqsou.grannylauncher.core.alert.AlertEvent
import hu.steintyqsou.grannylauncher.core.alert.AlertNotice
import hu.steintyqsou.grannylauncher.core.alert.AlertPayload
import hu.steintyqsou.grannylauncher.core.alert.AlertRouting
import hu.steintyqsou.grannylauncher.core.alert.AlertTarget
import hu.steintyqsou.grannylauncher.core.alert.AlertText
import hu.steintyqsou.grannylauncher.data.LauncherPreferences
import java.util.concurrent.Executors

/**
 * A riasztások egyetlen bejárata: `AlertCenter.report(context, esemény)`.
 *
 * Eldönti, kell-e szólni (be van-e kapcsolva az esemény, van-e címzett),
 * megírja a szöveget a launcher nyelvén, és a háttérben elküldi minden
 * gondozónak — rövid ébrentartó zárral, hogy lecsukott kijelzőnél se akadjon
 * el félúton. A küldések sorban mennek, egy szálon: két egyszerre érkező
 * esemény sem verseng a hálózatért.
 */
object AlertCenter {

    private const val TAG = "AlertCenter"
    private const val WAKE_MS = 60_000L

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "alerts") }

    /** Az utolsó küldés eredménye a beállítás-képernyőnek (pl. „2/2 elment”). */
    @Volatile
    var lastResult: Result? = null
        private set

    data class Result(val event: AlertEvent, val atMillis: Long, val sent: Int, val total: Int)

    fun report(context: Context, event: AlertEvent, percent: Int? = null, detail: String = "") {
        val app = context.applicationContext
        val preferences = LauncherPreferences(app)
        val config = preferences.alertConfig
        if (!config.wants(event) || !config.hasRecipients) return
        val notice = AlertNotice(event, System.currentTimeMillis(), percent, detail)
        val english = preferences.appLanguage() == AppLanguage.EN
        val clientId = preferences.mqttClientId

        val power = ContextCompat.getSystemService(app, PowerManager::class.java)
        val wake = power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "grannylauncher:alert")
        wake?.acquire(WAKE_MS)
        worker.execute {
            try {
                deliver(app, config, notice, english, clientId)
            } catch (e: Exception) {
                Log.w(TAG, "küldés hiba: ${e.message}")
            } finally {
                runCatching { if (wake?.isHeld == true) wake.release() }
            }
        }
    }

    private fun deliver(
        context: Context,
        config: AlertConfig,
        notice: AlertNotice,
        english: Boolean,
        clientId: String,
    ) {
        val text = AlertText.format(notice, config.compact, english, config.deviceName)
        val plan = AlertRouting.plan(config)
        var sent = 0
        for (delivery in plan) {
            if (send(context, config, delivery, text, notice, english, clientId)) sent++
        }
        Log.d(TAG, "${notice.event}: $sent/${plan.size} elment")
        lastResult = Result(notice.event, notice.atMillis, sent, plan.size)
    }

    private fun send(
        context: Context,
        config: AlertConfig,
        delivery: AlertDelivery,
        text: String,
        notice: AlertNotice,
        english: Boolean,
        clientId: String,
    ): Boolean {
        // Mind elmegy (nem all meg az elso sikernel): minden chat ID kapja meg.
        val ok = delivery.targets.map { sendTo(context, config, it, text, notice, english, clientId) }
        if (ok.any { it }) return true
        val fallback = delivery.fallback ?: return false
        Log.d(TAG, "${delivery.targets} nem ment, tartalék: $fallback")
        return sendTo(context, config, fallback, text, notice, english, clientId)
    }

    private fun sendTo(
        context: Context,
        config: AlertConfig,
        target: AlertTarget,
        text: String,
        notice: AlertNotice,
        english: Boolean,
        clientId: String,
    ): Boolean = when (target) {
        is AlertTarget.Sms -> SmsSender.send(context, target.number, text)
        is AlertTarget.Telegram -> TelegramSender.send(config.telegram.botToken, target.chatId, text)
        AlertTarget.Mqtt -> MqttSender.send(
            config.mqtt,
            clientId,
            AlertPayload.json(notice, text, english, config.deviceName),
        )
    }
}
