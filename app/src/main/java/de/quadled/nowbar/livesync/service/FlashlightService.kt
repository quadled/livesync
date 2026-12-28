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
import de.quadled.nowbar.livesync.receiver.FlashlightToggleReceiver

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
            ACTION_UPDATE -> updateNotification()
            ACTION_STOP -> {
                setFlashlight(false)
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val toggleIntent = PendingIntent.getBroadcast(
            this, 0,
            Intent(this, FlashlightToggleReceiver::class.java),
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
            .build().also { promote(it) }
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

    private fun promote(n: Notification) {
        try {
            val f = Notification::class.java.getDeclaredField("FLAG_PROMOTED_ONGOING").getInt(null)
            n.flags = n.flags or f
        } catch (_: Exception) {}
    }

    companion object {
        private const val NOTIF_ID = 2001
        const val ACTION_UPDATE = "de.quadled.nowbar.livesync.FLASH_UPDATE"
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

        fun toggle(ctx: Context) {
            val target = !isOn
            start(ctx)
            // Service kurz nach Start setzen lassen
            ctx.startForegroundService(Intent(ctx, FlashlightService::class.java).apply {
                putExtra("target_state", target)
                action = ACTION_UPDATE
            })
            // Direkt setzen
            val running = ctx as? FlashlightService
            running?.setFlashlight(target)
        }
    }
}
