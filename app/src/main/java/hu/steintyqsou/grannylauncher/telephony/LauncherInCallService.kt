package hu.steintyqsou.grannylauncher.telephony

import android.content.Intent
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import android.util.Log
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.ui.MainActivity

/**
 * A rendszer ezen keresztül adja át a hívásokat, ha a launcher az
 * alapértelmezett telefon-alkalmazás.
 *
 * A tényleges munka a [CallCenter]-ben van; ez az osztály csak a rendszer felé
 * néző kapu. Azért ilyen vékony, mert a rendszer bármikor létrehozhatja és
 * elpusztíthatja, és a hívás állapotát ez nem befolyásolhatja.
 */
class LauncherInCallService : InCallService() {

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallCenter.attach(this, call)
        wakeUpForCall()
    }

    /**
     * Hívás érkezésekor a launchert előre kell hozni — alvó képernyőnél ezt
     * senki más nem teszi meg helyettünk.
     *
     * Korábban a hívásfigyelő az Activity `onStart`/`onStop` párján ült, a
     * képernyő lekapcsolásakor viszont az Activity is megáll: csengéskor nem
     * futott le semmi, és a telefon némán rezgett tovább.
     */
    private fun wakeUpForCall() {
        // A wake lock kapcsolja fel a kijelzot; az Activity indulasa tartja
        // ebren. Rovid idore kerjuk el, hogy ne mentse le az akkut, ha valami
        // kozbejon.
        runCatching {
            val power = ContextCompat.getSystemService(this, PowerManager::class.java)
            @Suppress("DEPRECATION")
            power?.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                WAKE_TAG,
            )?.acquire(WAKE_MILLIS)
        }.onFailure { Log.w(TAG, "a képernyő nem ébreszthető", it) }

        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }.onFailure { Log.w(TAG, "a hívásképernyő nem hozható előre", it) }
    }

    private companion object {
        const val TAG = "InCallService"
        const val WAKE_TAG = "grannylauncher:hivas"
        const val WAKE_MILLIS = 30_000L
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        // A rendszer maga mondja meg, hogy nem fogadott hivas volt (nem mi talalgatunk).
        if (call.details?.disconnectCause?.code == android.telecom.DisconnectCause.MISSED) {
            hu.steintyqsou.grannylauncher.alert.AlertCenter.report(
                this,
                hu.steintyqsou.grannylauncher.core.alert.AlertEvent.MISSED_CALL,
                detail = call.details?.handle?.schemeSpecificPart.orEmpty(),
            )
        }
        CallCenter.detach(call)
    }

    @Deprecated("Android 14-tol a vegpont-esemenyek jonnek; alatta ez.")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        @Suppress("DEPRECATION")
        super.onCallAudioStateChanged(audioState)
        CallCenter.onAudioStateChanged(audioState)
    }

    // Android 14+: a hangutvonal vegpontokkal. A kihangositas ezeken megy -
    // a setAudioRoute ott mar elavult, es egyes gyartoknal nem is hat.
    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)
        CallCenter.onAvailableEndpoints(availableEndpoints)
    }

    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        super.onCallEndpointChanged(callEndpoint)
        CallCenter.onEndpointChanged(callEndpoint)
    }

    override fun onDestroy() {
        CallCenter.onServiceDestroyed()
        super.onDestroy()
    }
}
