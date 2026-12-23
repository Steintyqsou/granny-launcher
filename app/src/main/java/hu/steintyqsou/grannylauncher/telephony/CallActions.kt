package hu.steintyqsou.grannylauncher.telephony

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * A hívásműveletek natív úton. Android 9 (API 28) mindegyikhez elég:
 *  - fogadás: `acceptRingingCall()` — API 26 óta nyilvános;
 *  - bontás: `endCall()` — API 28 óta nyilvános. Régebben tényleg csak rejtett
 *    API-val vagy külső apppal (Tasker) ment, innen ered a hiedelem, hogy máshogy
 *    nem lehet. A minSdk 23, ezért az API-szint ellenőrzése itt nem formalitás.
 *
 * Minden metódus IGAZ/HAMIS-t ad vissza: a hívó ebből tudja, kell-e hibát jeleznie.
 */
class CallActions(private val context: Context) {

    private val telecom: TelecomManager?
        get() = ContextCompat.getSystemService(context, TelecomManager::class.java)

    private val audio: AudioManager?
        get() = ContextCompat.getSystemService(context, AudioManager::class.java)

    fun canPlaceCall(): Boolean = granted(Manifest.permission.CALL_PHONE)

    fun canControlCalls(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && granted(Manifest.permission.ANSWER_PHONE_CALLS)

    /** Az `endCall()` csak API 28-tól létezik. */
    fun canEndCall(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && granted(Manifest.permission.ANSWER_PHONE_CALLS)

    fun placeCall(number: String): Boolean {
        if (number.isBlank()) return false
        if (!canPlaceCall()) return false
        val intent = Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }
            .onFailure { Log.w(TAG, "a hívás nem indult el", it) }
            .getOrDefault(false)
    }

    // A lint nem lat at a canControlCalls()-on, ezert kimondjuk: az engedelyt
    // KOZVETLENUL a hivas elott ellenorizzuk, es a runCatching a SecurityException-t
    // is elkapja. Ket vedelem van, nem nulla.
    @SuppressLint("MissingPermission")
    fun answerCall(): Boolean {
        if (!canControlCalls()) return false
        return runCatching { telecom?.acceptRingingCall(); true }
            .onFailure { Log.w(TAG, "a fogadás nem sikerült", it) }
            .getOrDefault(false)
    }

    /** Csengő hívásnál elutasítás, folyamatban lévőnél lerakás — ugyanaz a hívás. */
    @SuppressLint("MissingPermission")
    fun endCall(): Boolean {
        if (!canEndCall()) return false
        return runCatching { telecom?.endCall() ?: false }
            .onFailure { Log.w(TAG, "a bontás nem sikerült", it) }
            .getOrDefault(false)
    }

    /**
     * Kihangosítás.
     *
     * A hangmód (`setMode(MODE_IN_CALL)`) BEÁLLÍTÁSA NEM megy: azt a
     * `MODIFY_PHONE_STATE` aláírás-szintű engedély védi, és a készülék naplója
     * ki is mondja — `MODIFY_PHONE_STATE Permission Denial: setMode(MODE_IN_CALL)`.
     * Hívás közben viszont a rendszer maga állítja be a módot, tehát nincs is rá
     * szükség: elég az útvonalat átkapcsolni.
     *
     * Ez csak a TARTALÉK: ha a launcher az alapértelmezett telefon-app, a
     * kihangosítás a Telecomon megy ([CallCenter.setSpeaker]). Ide akkor jutunk,
     * ha nem az:
     *  - Android 12-től `setCommunicationDevice` a beépített hangszóróra;
     *  - Android 8–11 között NINCS megbízható út — a `setSpeakerphoneOn`-t a
     *    Telecom ott visszaállítja, ezért nem is próbáljuk: hamis;
     *  - Android 8 alatt a régi `setSpeakerphoneOn` még működik.
     *
     * A visszatérési érték a TÉNYLEGESEN beállt állapotot méri, nem azt, hogy a
     * hívás lefutott — a némán nem ható kapcsoló így nem hazudik sikert.
     */
    fun setSpeakerphone(on: Boolean): Boolean {
        val am = audio ?: return false
        return runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (on) {
                        val hangszoro = am.availableCommunicationDevices
                            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                            ?: return@runCatching false
                        am.setCommunicationDevice(hangszoro)
                    } else {
                        am.clearCommunicationDevice()
                    }
                    isSpeakerphoneOn() == on
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> false
                else -> {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = on
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn == on
                }
            }
        }.onFailure { Log.w(TAG, "a kihangosítás nem állítható", it) }
            .getOrDefault(false)
    }

    fun isSpeakerphoneOn(): Boolean {
        val am = audio ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.communicationDevice?.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        } else {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn
        }
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "CallActions"
    }
}
