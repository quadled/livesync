package de.quadled.nowbar.livesync.service

import android.app.Notification
import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import de.quadled.nowbar.livesync.core.AppPreferences
import de.quadled.nowbar.livesync.core.LiveUpdateManager
import de.quadled.nowbar.livesync.receiver.OtpCopyReceiver

/**
 * Hoert eingehende Notifications aller Apps ab und spiegelt sie - sofern erlaubt -
 * als Live-Update-Capsule in die Samsung Now Bar.
 *
 * Kernregeln:
 *  - masterEnabled aus -> nichts spiegeln
 *  - Nur Pakete auf der Whitelist spiegeln
 *  - Eigene Notifications (LiveSync selbst) niemals spiegeln -> Endlosschleife verhindern
 *  - onNotificationRemoved: wenn die Original-Notification weg ist, auch die Capsule weg
 *    (das ist der Haupt-Bugfix gegenueber LiveBridge!)
 */
class LiveSyncNotificationListener : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())

    /**
     * Sicherheitsnetz: Vergleicht die Capsules mit den echten Benachrichtigungen.
     * onNotificationRemoved geht verloren, wenn das System LiveSync gerade angehalten hat.
     * Laeuft nur, solange Capsules sichtbar sind.
     */
    private val sweep = object : Runnable {
        override fun run() {
            val remaining = try {
                removeStale()
            } catch (e: RuntimeException) {
                Log.w(TAG, "Abgleich fehlgeschlagen", e)
                true
            }
            if (remaining && instance != null) handler.postDelayed(this, SWEEP_MS)
        }
    }

    /** true, wenn danach noch Capsules da sind. */
    private fun removeStale(): Boolean {
        val mirrored = LiveUpdateManager.mirroredKeys(this)
        if (mirrored.isEmpty()) return false
        val alive = activeNotifications.mapTo(HashSet()) { it.key }
        val stale = mirrored.filter { it !in alive }
        stale.forEach { LiveUpdateManager.cancelMirror(this, it) }
        return stale.size < mirrored.size
    }

    private fun scheduleSweep(delay: Long) {
        handler.removeCallbacks(sweep)
        handler.postDelayed(sweep, delay)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        scheduleSweep(0)
        Log.i(TAG, "Notification-Listener verbunden")
    }

    override fun onListenerDisconnected() {
        instance = null
        handler.removeCallbacks(sweep)
        super.onListenerDisconnected()
        // Hat das System die Verbindung getrennt, gleich wieder verbinden
        requestRebind(ComponentName(this, LiveSyncNotificationListener::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (!AppPreferences.masterEnabled) return
        if (sbn.packageName == packageName) return // niemals sich selbst spiegeln
        if (!AppPreferences.isAppAllowed(sbn.packageName)) return
        // Gruppen-Zusammenfassungen (z.B. "3 neue Nachrichten") waeren doppelt
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (!sbn.isClearable && !isOngoingMedia(sbn)) {
            // System-/Dauer-Notifications ueberspringen, ausser Media-Player
            return
        }

        try {
            LiveUpdateManager.mirrorFromNotification(this, sbn)
            scheduleSweep(SWEEP_MS)
        } catch (t: Throwable) {
            Log.e(TAG, "Spiegeln fehlgeschlagen: ${t.message}", t)
        }

        // OTP-Codes automatisch kopieren
        if (AppPreferences.otpCopyEnabled) {
            OtpCopyReceiver.maybeCopyOtp(this, sbn)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        // Capsule entfernen sobald Original weg ist
        LiveUpdateManager.cancelMirror(this, sbn.key)
        scheduleSweep(500)
    }

    private fun isOngoingMedia(sbn: StatusBarNotification): Boolean {
        return sbn.notification?.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
    }

    companion object {
        private const val TAG = "LiveSyncNL"
        private const val SWEEP_MS = 3_000L

        @Volatile
        private var instance: LiveSyncNotificationListener? = null

        /** true bei Dauer-Notifications wie Musik-Playern: die bleiben nach dem Klick. */
        fun isPersistent(key: String): Boolean = try {
            instance?.getActiveNotifications(arrayOf(key))?.firstOrNull()?.isClearable == false
        } catch (e: RuntimeException) {
            false
        }

        fun dismissOriginal(key: String) {
            try {
                instance?.cancelNotification(key)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Original konnte nicht entfernt werden", e)
            }
        }
    }
}
