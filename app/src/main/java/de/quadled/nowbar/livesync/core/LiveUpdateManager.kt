package de.quadled.nowbar.livesync.core

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import de.quadled.nowbar.livesync.LiveSyncApp
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.receiver.CapsuleClickReceiver
import de.quadled.nowbar.livesync.receiver.CapsuleDeleteReceiver

/**
 * Baut und verwaltet die gespiegelten Live-Update-Notifications (Now Bar Capsules).
 *
 * Kern-Features:
 *  - setOngoing + "promoted ongoing" damit One UI die Notification in die Now Bar packt
 *  - Klick auf Capsule: wird ueber CapsuleClickReceiver gewrapped, der zuerst das
 *    ORIGINAL contentIntent der gespiegelten Notification ausloest (also z.B. WhatsApp
 *    im richtigen Chat aufmacht) und DANN die Spiegel-Capsule selbst cancelt.
 *  - Weggewischt durch den User: CapsuleDeleteReceiver loggt + cancelt auch im eigenen
 *    State.
 */
object LiveUpdateManager {

    /** Eigene IDs fuer gespiegelte Notifications (abgeleitet vom Original-Key) */
    fun mirrorId(sbn: StatusBarNotification): Int = sbn.key.hashCode()

    fun mirrorFromNotification(ctx: Context, sbn: StatusBarNotification) {
        val original = sbn.notification ?: return
        val extras = original.extras

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: sbn.packageName
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val mirrorId = mirrorId(sbn)

        // Original-Intent in einen Wrapper packen
        val clickIntent = Intent(ctx, CapsuleClickReceiver::class.java).apply {
            action = CapsuleClickReceiver.ACTION_CLICK
            putExtra(CapsuleClickReceiver.EXTRA_MIRROR_ID, mirrorId)
            putExtra(CapsuleClickReceiver.EXTRA_ORIGINAL_KEY, sbn.key)
            // Original PendingIntent als Parcelable mitgeben
            putExtra(CapsuleClickReceiver.EXTRA_ORIGINAL_INTENT, original.contentIntent)
        }
        val wrappedClick = PendingIntent.getBroadcast(
            ctx, mirrorId, clickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val deleteIntent = Intent(ctx, CapsuleDeleteReceiver::class.java).apply {
            putExtra(CapsuleDeleteReceiver.EXTRA_MIRROR_ID, mirrorId)
            putExtra(CapsuleDeleteReceiver.EXTRA_ORIGINAL_KEY, sbn.key)
        }
        val wrappedDelete = PendingIntent.getBroadcast(
            ctx, mirrorId + 1, deleteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(ctx, LiveSyncApp.CHANNEL_MIRROR)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(wrappedClick)
            .setDeleteIntent(wrappedDelete)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setShowWhen(true)
            .setWhen(sbn.postTime)

        // Icon der Original-App uebernehmen wenn moeglich
        try {
            val appIcon = ctx.packageManager.getApplicationIcon(sbn.packageName)
            builder.setLargeIcon(iconToBitmap(appIcon))
        } catch (_: Exception) { /* ignorieren */ }

        val notification = builder.build()

        // Android 16: promoted ongoing fuer Now Bar
        try {
            val field = Notification::class.java.getDeclaredField("FLAG_PROMOTED_ONGOING")
            val flag = field.getInt(null)
            notification.flags = notification.flags or flag
        } catch (_: Exception) {
            // Fallback: nur ongoing + silent
        }

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(mirrorId, notification)
    }

    fun cancelMirror(ctx: Context, mirrorId: Int) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(mirrorId)
    }

    fun cancelMirrorFor(ctx: Context, sbn: StatusBarNotification) {
        cancelMirror(ctx, mirrorId(sbn))
    }

    private fun iconToBitmap(drawable: android.graphics.drawable.Drawable): android.graphics.Bitmap {
        val w = drawable.intrinsicWidth.coerceAtLeast(96)
        val h = drawable.intrinsicHeight.coerceAtLeast(96)
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bmp
    }
}
