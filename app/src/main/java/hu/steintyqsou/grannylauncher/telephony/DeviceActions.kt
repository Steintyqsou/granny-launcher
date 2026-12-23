package hu.steintyqsou.grannylauncher.telephony

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.sms.DefaultSms
import hu.steintyqsou.grannylauncher.sms.SmsStore

/** SMS-küldés és vaku — a hívástól független készülékműveletek. */
class DeviceActions(private val context: Context) {

    private val cameraManager: CameraManager?
        get() = ContextCompat.getSystemService(context, CameraManager::class.java)

    fun canSendSms(): Boolean = granted(Manifest.permission.SEND_SMS)

    /**
     * SMS küldése. Hosszú szöveghez darabolás kell — egyben átadva a rendszer
     * csendben levágja 160 karakternél, és a címzett a mondat közepén kapja meg.
     */
    fun sendSms(address: String, text: String): Boolean {
        if (address.isBlank() || text.isBlank() || !canSendSms()) return false
        return runCatching {
            @Suppress("DEPRECATION")
            val manager = SmsManager.getDefault()
            val parts = manager.divideMessage(text)
            if (parts.size > 1) {
                manager.sendMultipartTextMessage(address, null, parts, null, null)
            } else {
                manager.sendTextMessage(address, null, text, null, null)
            }
            // Alapertelmezett SMS-appkent a rendszer NEM menti el az elkuldottet:
            // enelkul a sajat uzenet hianyozna a csevegesbol.
            if (DefaultSms.isDefault(context)) SmsStore.insertSentSms(context, address, text)
            true
        }.onFailure { Log.w(TAG, "az SMS nem ment el", it) }.getOrDefault(false)
    }

    val hasFlash: Boolean
        get() = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)

    fun setTorch(on: Boolean): Boolean {
        val manager = cameraManager ?: return false
        return runCatching {
            val id = manager.cameraIdList.firstOrNull { cameraId ->
                manager.getCameraCharacteristics(cameraId)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            manager.setTorchMode(id, on)
            true
        }.onFailure { Log.w(TAG, "a vaku nem kapcsolható", it) }.getOrDefault(false)
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "DeviceActions"
    }
}
