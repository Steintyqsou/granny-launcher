package hu.steintyqsou.grannylauncher.telephony

import android.os.Build
import android.os.OutcomeReceiver
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.CallEndpointException
import android.telecom.InCallService
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.core.CallPhase

/**
 * A hívás egyetlen forrása, ha a launcher az alapértelmezett telefon-alkalmazás.
 *
 * Így nem következtetünk, hanem **megkapjuk**: mikor csenget, mikor csak kicseng,
 * és pontosan mikor vette fel a másik fél (`getConnectTimeMillis()`). Ez az egyetlen
 * módja, hogy kimenő hívásnál is tudjuk a felvétel pillanatát — a
 * `TelephonyManager` `OFFHOOK`-ja ott már a tárcsázáskor bekapcsol.
 */
object CallCenter {

    data class Snapshot(
        val phase: CallPhase = CallPhase.IDLE,
        val number: String = "",
        /** A hálózat által küldött név, ha van. Legtöbbször üres. */
        val callerName: String = "",
        /** Rendszeróra szerinti idő, amikor a másik fél felvette. 0, ha még nem. */
        val connectTimeMillis: Long = 0L,
        val speakerOn: Boolean = false,
    )

    @Volatile
    var current: Snapshot = Snapshot()
        private set

    private var service: InCallService? = null
    private var call: Call? = null
    private val listeners = mutableSetOf<(Snapshot) -> Unit>()

    /** Igaz, ha a rendszer tényleg minket bíz meg a hívások kezelésével. */
    val isInControl: Boolean get() = service != null

    private val callback = object : Call.Callback() {
        override fun onStateChanged(changed: Call, state: Int) = publish()
        override fun onDetailsChanged(changed: Call, details: Call.Details) = publish()
    }

    @Synchronized
    fun attach(inCallService: InCallService, newCall: Call) {
        service = inCallService
        call?.unregisterCallback(callback)
        call = newCall
        newCall.registerCallback(callback)
        publish()
    }

    @Synchronized
    fun detach(removed: Call) {
        removed.unregisterCallback(callback)
        if (call === removed) call = null
        publish()
    }

    @Synchronized
    fun onAudioStateChanged(state: CallAudioState) {
        current = current.copy(speakerOn = state.route == CallAudioState.ROUTE_SPEAKER)
        notifyListeners()
    }

    @Synchronized
    fun onServiceDestroyed() {
        call?.unregisterCallback(callback)
        call = null
        service = null
        endpoints = emptyList()
        publish()
    }

    fun answer() = withCall("fogadás") { it.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY) }

    /** Csengő hívásnál elutasítás, folyamatban lévőnél lerakás. */
    fun hangUp() = withCall("bontás") {
        if (it.state == Call.STATE_RINGING) it.reject(false, null) else it.disconnect()
    }

    fun playDtmf(digit: Char) = withCall("billentyű") {
        it.playDtmfTone(digit)
        it.stopDtmfTone()
    }

    /**
     * Kihangosítás a TELEFON-APP jogán — nem az `AudioManager.setSpeakerphoneOn`-nal.
     *
     * Az utóbbi Android 8 fölött a hívás hangjára nem hat megbízhatóan: a
     * Telecom a saját útvonalát visszaállítja. A hívás hangútvonalát a
     * hívást kezelő app kérheti a Telecomtól:
     *  - Android 14-től `requestCallEndpointChange` (a `setAudioRoute` itt már
     *    elavult, és egyes gyártóknál nem is hat);
     *  - alatta `setAudioRoute`.
     *
     * Kikapcsoláskor nem vakon a fülhallgató: ha vezetékes fejhallgató van
     * bedugva, az a helyes cél, különben a hang egy nem létező útvonalra menne.
     */
    fun setSpeaker(on: Boolean): Boolean {
        val active = service ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && endpoints.isNotEmpty()) {
            return setSpeakerEndpoint(active, on)
        }
        return runCatching {
            @Suppress("DEPRECATION")
            active.setAudioRoute(
                if (on) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_WIRED_OR_EARPIECE
            )
            true
        }.onFailure { Log.w(TAG, "a hangútvonal nem állítható", it) }.getOrDefault(false)
    }

    /** Android 14+: a rendszer által felkínált végpontok. Üres, amíg nem jelentette. */
    @Volatile
    private var endpoints: List<Any> = emptyList()

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun onAvailableEndpoints(available: List<CallEndpoint>) {
        endpoints = available
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @Synchronized
    fun onEndpointChanged(endpoint: CallEndpoint) {
        current = current.copy(speakerOn = endpoint.endpointType == CallEndpoint.TYPE_SPEAKER)
        notifyListeners()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun setSpeakerEndpoint(active: InCallService, on: Boolean): Boolean {
        val lista = endpoints.filterIsInstance<CallEndpoint>()
        fun tipus(t: Int) = lista.firstOrNull { it.endpointType == t }
        val cel = if (on) {
            tipus(CallEndpoint.TYPE_SPEAKER)
        } else {
            tipus(CallEndpoint.TYPE_WIRED_HEADSET) ?: tipus(CallEndpoint.TYPE_EARPIECE)
        }
        if (cel == null) {
            Log.w(TAG, "nincs megfelelő végpont (kihangosítás=$on): ${lista.map { it.endpointType }}")
            return false
        }
        return runCatching {
            active.requestCallEndpointChange(
                cel,
                ContextCompat.getMainExecutor(active),
                object : OutcomeReceiver<Void, CallEndpointException> {
                    override fun onResult(result: Void?) = Unit
                    override fun onError(error: CallEndpointException) {
                        Log.w(TAG, "a végpont nem váltható: ${error.code}", error)
                    }
                },
            )
            true
        }.onFailure { Log.w(TAG, "a végpont nem váltható", it) }.getOrDefault(false)
    }

    @Synchronized
    fun addListener(listener: (Snapshot) -> Unit) {
        listeners.add(listener)
        listener(current)
    }

    @Synchronized
    fun removeListener(listener: (Snapshot) -> Unit) {
        listeners.remove(listener)
    }

    private fun withCall(mit: String, action: (Call) -> Unit): Boolean {
        val active = call ?: return false
        return runCatching { action(active); true }
            .onFailure { Log.w(TAG, "a $mit nem sikerült", it) }
            .getOrDefault(false)
    }

    private fun publish() {
        val active = call
        current = if (active == null) {
            Snapshot(speakerOn = current.speakerOn)
        } else {
            val details = active.details
            Snapshot(
                phase = phaseOf(active.state),
                // A handle a szokasos ut; ha a halozat atjaron keresztul hivunk,
                // az eredeti cim viszi a valodi szamot.
                number = details?.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() }
                    ?: details?.gatewayInfo?.originalAddress?.schemeSpecificPart.orEmpty(),
                callerName = details?.callerDisplayName?.trim().orEmpty(),
                // A getConnectTimeMillis csak akkor ad erteket, ha a masik fel
                // MAR FELVETTE. Kicsenges kozben 0 - pontosan ezt akartuk.
                connectTimeMillis = details?.connectTimeMillis ?: 0L,
                speakerOn = current.speakerOn,
            )
        }
        notifyListeners()
    }

    private fun notifyListeners() {
        listeners.toList().forEach { it(current) }
    }

    private fun phaseOf(state: Int): CallPhase = when (state) {
        Call.STATE_RINGING -> CallPhase.RINGING
        Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_SELECT_PHONE_ACCOUNT ->
            CallPhase.DIALING
        Call.STATE_ACTIVE, Call.STATE_HOLDING -> CallPhase.ACTIVE
        else -> CallPhase.IDLE
    }

    private const val TAG = "CallCenter"
}
