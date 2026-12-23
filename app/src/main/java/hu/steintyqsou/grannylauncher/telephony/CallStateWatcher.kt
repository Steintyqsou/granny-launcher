package hu.steintyqsou.grannylauncher.telephony

import android.content.Context
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * A hívásállapot és a hívó számának figyelése az app FOLYAMATÁBÓL.
 *
 * A manifestbe tett receiver ezen a készüléken nem kapja meg a számot: a rendszer
 * naplója szerint a számot vivő broadcast `READ_PRIVILEGED_PHONE_STATE`-et kér,
 * ami aláírás-szintű, és ugyanezt kapja a Tasker is. A `PhoneStateListener`
 * viszont a saját folyamatunkban fut, és `READ_CALL_LOG` + `READ_PHONE_STATE`
 * birtokában megkapja a hívó számát.
 *
 * Ezért a receiver a hátteret fedi (állapot), ez pedig az előteret (állapot + szám).
 */
class CallStateWatcher(private val context: Context) {

    private var listener: PhoneStateListener? = null

    fun start() {
        if (listener != null) return
        val manager = ContextCompat.getSystemService(context, TelephonyManager::class.java) ?: return

        val created = object : PhoneStateListener() {
            @Deprecated("A számot hozó alak API 31-ig él; a minSdk 23, a cél 34.")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                CallState.update(
                    when (state) {
                        TelephonyManager.CALL_STATE_RINGING -> CallState.Phase.RINGING
                        TelephonyManager.CALL_STATE_OFFHOOK -> CallState.Phase.ACTIVE
                        else -> CallState.Phase.IDLE
                    },
                    phoneNumber.orEmpty(),
                )
            }
        }
        listener = created
        runCatching { manager.listen(created, PhoneStateListener.LISTEN_CALL_STATE) }
    }

    fun stop() {
        val current = listener ?: return
        listener = null
        val manager = ContextCompat.getSystemService(context, TelephonyManager::class.java) ?: return
        runCatching { manager.listen(current, PhoneStateListener.LISTEN_NONE) }
    }
}
