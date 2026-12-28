package de.quadled.nowbar.livesync.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import de.quadled.nowbar.livesync.LiveSyncApp
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.LiveUpdateManager

/**
 * Zeigt eine Taschenlampen-Capsule in der Now Bar.
 * Klick auf die Capsule toggelt das Licht, die Capsule bleibt.
 */
class FlashlightService : Service() {

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> setFlashlight(!isOn)
            ACTION_STOP -> {
                setFlashlight(false)
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val toggleIntent = PendingIntent.getForegroundService(
            this, 0,
            Intent(this, FlashlightService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val state = if (isOn) getString(R.string.flashlight_on) else getString(R.string.flashlight_off)

        return NotificationCompat.Builder(this, LiveSyncApp.CHANNEL_OWN)
            .setSmallIcon(R.drawable.ic_flashlight)
            .setContentTitle(getString(R.string.flashlight_title))
            .setContentText(state)
            .setContentIntent(toggleIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addExtras(LiveUpdateManager.promotedExtras(if (isOn) "An" else "Aus"))
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NOTIF_ID, buildNotification())
    }

    private fun setFlashlight(on: Boolean) {
        val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it)
            .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            ?: return
        try {
            cm.setTorchMode(id, on)
            isOn = on
            updateNotification()
        } catch (_: Throwable) { /* ignorieren */ }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIF_ID = 2001
        const val ACTION_TOGGLE = "de.quadled.nowbar.livesync.FLASH_TOGGLE"
        const val ACTION_STOP = "de.quadled.nowbar.livesync.FLASH_STOP"

        var isOn = false
            private set

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, FlashlightService::class.java))
        }

        fun stop(ctx: Context) {
            val i = Intent(ctx, FlashlightService::class.java).apply { action = ACTION_STOP }
            ctx.startForegroundService(i)
        }
    }
}
