package de.quadled.nowbar.livesync.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.TrafficStats
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import de.quadled.nowbar.livesync.LiveSyncApp
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.LiveUpdateManager

/**
 * Zeigt Live-Download/Upload-Geschwindigkeit in der Now Bar.
 */
class NetworkSpeedService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastRx = 0L
    private var lastTx = 0L
    private var lastTime = 0L

    private val ticker = object : Runnable {
        override fun run() {
            updateSpeed()
            handler.postDelayed(this, 1500L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        lastRx = TrafficStats.getTotalRxBytes()
        lastTx = TrafficStats.getTotalTxBytes()
        lastTime = System.currentTimeMillis()
        startForeground(NOTIF_ID, buildNotification("0 KB/s", "0 KB/s"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        handler.post(ticker)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateSpeed() {
        val now = System.currentTimeMillis()
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val dt = ((now - lastTime).coerceAtLeast(1)).toDouble() / 1000.0
        val down = ((rx - lastRx) / dt).toLong()
        val up = ((tx - lastTx) / dt).toLong()
        lastRx = rx; lastTx = tx; lastTime = now

        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NOTIF_ID, buildNotification(format(down), format(up)))
    }

    private fun format(bytes: Long): String = when {
        bytes >= 1_000_000 -> String.format("%.1f MB/s", bytes / 1_000_000.0)
        bytes >= 1_000     -> String.format("%.0f KB/s", bytes / 1_000.0)
        else               -> "$bytes B/s"
    }

    private fun buildNotification(down: String, up: String): Notification {
        // Klick oeffnet die Netzwerk-Einstellungen
        val settings = PendingIntent.getActivity(
            this, 0, Intent(Settings.ACTION_WIRELESS_SETTINGS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, LiveSyncApp.CHANNEL_OWN)
            .setSmallIcon(R.drawable.ic_network)
            .setColor(0xFF00796B.toInt())
            .setContentTitle(getString(R.string.netspeed_title))
            .setContentText("\u2b07 $down   \u2b06 $up")
            .setContentIntent(settings)
            .setOnlyAlertOnce(true)
            // Kein Popup, nur Capsule
            .setGroup("own:network")
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addExtras(
                LiveUpdateManager.ownExtras(
                    this, getString(R.string.netspeed_title), "\u2b07 $down   \u2b06 $up",
                    down, R.drawable.ic_network, 0xFF00796B.toInt()
                )
            )
            .build()
    }

    companion object {
        private const val NOTIF_ID = 3001
        fun start(ctx: android.content.Context) {
            ctx.startForegroundService(Intent(ctx, NetworkSpeedService::class.java))
        }
        fun stop(ctx: android.content.Context) {
            ctx.stopService(Intent(ctx, NetworkSpeedService::class.java))
        }
    }
}
