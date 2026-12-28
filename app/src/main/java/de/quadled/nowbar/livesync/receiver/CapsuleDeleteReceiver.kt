package de.quadled.nowbar.livesync.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Wird ausgeloest wenn der User die Spiegel-Capsule weggewischt hat.
 * Sorgt dafuer dass der eigene State sauber bleibt (und doppeltes Spiegeln verhindert wird).
 */
class CapsuleDeleteReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val mirrorId = intent.getIntExtra(EXTRA_MIRROR_ID, -1)
        if (mirrorId != -1) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(mirrorId)
        }
        Log.d(TAG, "Spiegel-Capsule vom User entfernt (id=$mirrorId)")
    }

    companion object {
        const val EXTRA_MIRROR_ID = "mirror_id"
        const val EXTRA_ORIGINAL_KEY = "original_key"
        private const val TAG = "CapsuleDelete"
    }
}
