package de.quadled.nowbar.livesync.service

import android.app.Notification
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

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        Log.i(TAG, "Notification-Listener verbunden")
    }

    override fun onListenerDisconnected() {
        instance = null
        super.onListenerDisconnected()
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
    }

    private fun isOngoingMedia(sbn: StatusBarNotification): Boolean {
        return sbn.notification?.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
    }

    companion object {
        private const val TAG = "LiveSyncNL"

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
