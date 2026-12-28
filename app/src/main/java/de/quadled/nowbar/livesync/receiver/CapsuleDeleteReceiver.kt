package de.quadled.nowbar.livesync.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.quadled.nowbar.livesync.service.LiveSyncNotificationListener

/** User hat die Capsule weggewischt -> Original-Benachrichtigung auch entfernen. */
class CapsuleDeleteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.getStringExtra(EXTRA_KEY)?.let { LiveSyncNotificationListener.dismissOriginal(it) }
    }

    companion object {
        const val EXTRA_KEY = "key"
    }
}
