package de.quadled.nowbar.livesync.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import de.quadled.nowbar.livesync.LiveSyncApp
import de.quadled.nowbar.livesync.R

/**
 * Minimaler Foreground-Service der die App am Leben haelt, damit der
 * NotificationListenerService nicht vom System gekillt wird.
 */
class KeepAliveService : Service() {

    override fun onCreate() {
        super.onCreate()
        val notif = NotificationCompat.Builder(this, LiveSyncApp.CHANNEL_KEEP_ALIVE)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.keepalive_title))
            .setContentText(getString(R.string.keepalive_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

        startForeground(
            NOTIF_ID,
            notif,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIF_ID = 1001

        fun start(ctx: Context) {
            val i = Intent(ctx, KeepAliveService::class.java)
            ctx.startForegroundService(i)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, KeepAliveService::class.java))
        }
    }
}
