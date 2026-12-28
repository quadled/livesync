package de.quadled.nowbar.livesync.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import de.quadled.nowbar.livesync.LiveSyncApp
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.LiveUpdateManager

/**
 * Taschenlampen-Capsule: Tippen schaltet das Licht um, die Capsule bleibt.
 * Der Zustand kommt direkt vom System und stimmt deshalb auch dann, wenn das Licht
 * ueber die Schnelleinstellungen geschaltet wird.
 */
class FlashlightService : Service() {

    private lateinit var camera: CameraManager
    private var cameraId: String? = null
    private var isOn = false
    private var problem = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            if (id != cameraId) return
            isOn = enabled
            problem = false
            updateNotification()
        }

        override fun onTorchModeUnavailable(id: String) {
            if (id != cameraId) return
            isOn = false
            updateNotification()
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        camera = getSystemService(CameraManager::class.java)
        cameraId = findFlash()
        problem = cameraId == null
        camera.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_ON -> setTorch(true)
            ACTION_TOGGLE -> setTorch(!isOn)
        }
        updateNotification()
        return START_STICKY
    }

    override fun onDestroy() {
        camera.unregisterTorchCallback(torchCallback)
        if (isOn) setTorch(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Bevorzugt die Rueckkamera, manche Handys melden mehrere Blitze. */
    private fun findFlash(): String? = try {
        val withFlash = camera.cameraIdList.filter {
            camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        withFlash.firstOrNull {
            camera.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
        } ?: withFlash.firstOrNull()
    } catch (e: Exception) {
        Log.e(TAG, "Kein Blitz gefunden", e)
        null
    }

    private fun setTorch(on: Boolean) {
        val id = cameraId ?: return
        try {
            camera.setTorchMode(id, on)
            problem = false
        } catch (e: Exception) {
            Log.e(TAG, "Taschenlampe laesst sich nicht schalten", e)
            problem = true
        }
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val toggle = PendingIntent.getForegroundService(
            this, 0,
            Intent(this, FlashlightService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = when {
            problem -> R.string.flashlight_problem
            isOn -> R.string.flashlight_on
            else -> R.string.flashlight_off
        }
        return NotificationCompat.Builder(this, LiveSyncApp.CHANNEL_OWN)
            .setSmallIcon(R.drawable.ic_flashlight)
            .setColor(if (isOn) 0xFFB26A00.toInt() else 0xFF455A64.toInt())
            .setContentTitle(getString(R.string.flashlight_title))
            .setContentText(getString(text))
            .setContentIntent(toggle)
            .addAction(0, getString(if (isOn) R.string.flashlight_turn_off else R.string.flashlight_turn_on), toggle)
            .setOnlyAlertOnce(true)
            // Kein Popup, nur Capsule
            .setGroup("own:flashlight")
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .setOngoing(true)
            .addExtras(
                LiveUpdateManager.ownExtras(
                    this, getString(R.string.flashlight_title), getString(text),
                    if (isOn) "An" else "Aus", R.drawable.ic_flashlight,
                    if (isOn) 0xFFB26A00.toInt() else 0xFF455A64.toInt(), hasActions = true
                )
            )
            .build()
    }

    companion object {
        private const val TAG = "Flashlight"
        private const val NOTIF_ID = 2001
        private const val ACTION_ON = "de.quadled.nowbar.livesync.FLASH_ON"
        private const val ACTION_TOGGLE = "de.quadled.nowbar.livesync.FLASH_TOGGLE"

        fun start(ctx: Context, turnOn: Boolean) {
            val intent = Intent(ctx, FlashlightService::class.java)
            if (turnOn) intent.action = ACTION_ON
            ctx.startForegroundService(intent)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, FlashlightService::class.java))
        }
    }
}
