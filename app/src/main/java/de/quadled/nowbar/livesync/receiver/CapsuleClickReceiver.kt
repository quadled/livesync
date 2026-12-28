package de.quadled.nowbar.livesync.receiver

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Wird vom Capsule-Klick ausgeloest.
 *
 *  1. Sendet das ORIGINAL contentIntent der gespiegelten Notification
 *     -> oeffnet also z.B. WhatsApp direkt im richtigen Chat statt LiveSync selbst
 *  2. Cancelt danach die Spiegel-Capsule aus der Now Bar
 *
 * Das ist der zentrale Fix gegenueber LiveBridge, wo Klicks oft ins Leere liefen
 * oder bei LiveBridge selbst gelandet sind.
 */
class CapsuleClickReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CLICK) return

        val mirrorId = intent.getIntExtra(EXTRA_MIRROR_ID, -1)
        val original: PendingIntent? =
            intent.getParcelableExtra(EXTRA_ORIGINAL_INTENT, PendingIntent::class.java)

        // 1) Original-Intent ausloesen (App oeffnen am richtigen Ort)
        try {
            original?.send()
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "Original contentIntent war canceled: ${e.message}")
        } catch (t: Throwable) {
            Log.e(TAG, "Original-Intent fehlgeschlagen: ${t.message}", t)
        }

        // 2) Spiegel-Capsule aus der Now Bar entfernen
        if (mirrorId != -1) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(mirrorId)
        }
    }

    companion object {
        const val ACTION_CLICK = "de.quadled.nowbar.livesync.CAPSULE_CLICK"
        const val EXTRA_MIRROR_ID = "mirror_id"
        const val EXTRA_ORIGINAL_KEY = "original_key"
        const val EXTRA_ORIGINAL_INTENT = "original_intent"
        private const val TAG = "CapsuleClick"
    }
}
