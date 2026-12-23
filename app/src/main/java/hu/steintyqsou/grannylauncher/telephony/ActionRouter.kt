package hu.steintyqsou.grannylauncher.telephony

import android.content.Context
import android.util.Log

/**
 * A telefonos műveletek egy helyen — mind natívan.
 *
 * A visszaadott [Outcome] megmondja, sikerült-e; a hívó ebből tudja, kell-e
 * hibát kiírnia.
 */
class ActionRouter(context: Context) {

    private val calls = CallActions(context)
    private val device = DeviceActions(context)

    enum class Outcome { NATIVE, FAILED }

    fun placeCall(number: String) = route("CALL") { calls.placeCall(number) }

    // Ha a launcher az alapertelmezett telefon-app, a Call objektumon keresztul
    // megy minden: az a hivas kozvetlen vezerlese, nem egy kulso kerelem.
    fun answerCall() = route("ANSWER") {
        if (CallCenter.isInControl) CallCenter.answer() else calls.answerCall()
    }

    fun rejectCall() = route("REJECT") {
        if (CallCenter.isInControl) CallCenter.hangUp() else calls.endCall()
    }

    fun hangUp() = route("HANGUP") {
        if (CallCenter.isInControl) CallCenter.hangUp() else calls.endCall()
    }

    fun setSpeakerphone(on: Boolean) = route("SPEAKER") {
        if (CallCenter.isInControl) CallCenter.setSpeaker(on) else calls.setSpeakerphone(on)
    }

    fun sendSms(address: String, text: String) = route("SEND_SMS") { device.sendSms(address, text) }

    fun setTorch(on: Boolean) = route("FLASH") { device.setTorch(on) }

    fun sendDtmf(digit: String) = route("DTMF") {
        val ch = digit.firstOrNull() ?: return@route false
        CallCenter.isInControl && CallCenter.playDtmf(ch)
    }

    /**
     * A hangútvonal TÉNYLEGES állapota. A hívásképernyő gombja ezt mutassa, ne a
     * beállítást — különben már a nulladik másodpercben kihangosítottnak
     * látszana, holott a rendszer még fülhallgatón szól.
     */
    fun isSpeakerphoneOn(): Boolean =
        if (CallCenter.isInControl) CallCenter.current.speakerOn else calls.isSpeakerphoneOn()

    private fun route(name: String, native: () -> Boolean): Outcome {
        if (native()) return Outcome.NATIVE
        Log.w(TAG, "$name: nem sikerült")
        return Outcome.FAILED
    }

    private companion object {
        const val TAG = "ActionRouter"
    }
}