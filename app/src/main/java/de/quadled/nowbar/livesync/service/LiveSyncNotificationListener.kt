package de.quadled.nowbar.livesync.service

import android.app.Notification
import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import de.quadled.nowbar.livesync.core.AppPreferences
import de.quadled.nowbar.livesync.core.AppUsage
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
        val mirrored = LiveUpdateManager.mirrored(this)
        val hidden = AppPreferences.hiddenKeys
        if (hidden.any { it !in mirrored }) AppPreferences.hiddenKeys = hidden intersect mirrored.keys
        if (mirrored.isEmpty()) return false

        val alive = activeNotifications.mapTo(HashSet()) { it.key }
        val hiddenShown = mirrored.filterKeys { it in hidden && it !in alive }
        val opened = AppUsage.openedSince(this, hiddenShown.values.minOrNull())
        val stale = mirrored.filter { (key, since) ->
            when (key) {
                in alive -> false
                // Selbst entfernt: Capsule bleibt, bis die App geoeffnet wurde
                in hidden -> (opened[packageOf(key)] ?: 0L) > since
                else -> true
            }
        }
        stale.keys.forEach { LiveUpdateManager.cancelMirror(this, it) }
        return stale.size < mirrored.size
    }

    /** Aufbau des Keys: Nutzer|Paket|ID|Tag|UID */
    private fun packageOf(key: String) = key.split('|').getOrElse(1) { "" }

    private val pendingHides = HashMap<String, Runnable>()

    /** Entfernt das Original erst nach ein paar Sekunden, damit Ton und Popup noch kommen. */
    private fun scheduleHide(sbn: StatusBarNotification) {
        val key = sbn.key
        pendingHides.remove(key)?.let { handler.removeCallbacks(it) }
        AppPreferences.hiddenKeys -= key
        if (!AppPreferences.hideOriginal || !sbn.isClearable || isOngoingMedia(sbn)) return
        val task = Runnable {
            pendingHides.remove(key)
            try {
                hideOriginal(sbn)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Original konnte nicht ausgeblendet werden", e)
            }
        }
        pendingHides[key] = task
        handler.postDelayed(task, HIDE_DELAY_MS)
    }

    private fun hideOriginal(sbn: StatusBarNotification) {
        // Nie das Original loeschen, wenn die Capsule gar nicht angezeigt wird
        if (sbn.key !in LiveUpdateManager.mirrored(this)) return
        val active = activeNotifications
        if (active.none { it.key == sbn.key }) return
        AppPreferences.hiddenKeys += sbn.key
        cancelNotification(sbn.key)

        // Uebrig gebliebene Zusammenfassung ("1 neue Nachricht") ebenfalls entfernen
        val group = active.filter { it.groupKey == sbn.groupKey && it.key != sbn.key }
        val (summaries, others) = group.partition {
            it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
        }
        if (others.isEmpty()) summaries.filter { it.isClearable }.forEach { cancelNotification(it.key) }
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
        handler.removeCallbacksAndMessages(null)
        pendingHides.clear()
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
            scheduleHide(sbn)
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
        // Haben wir das Original selbst ausgeblendet, bleibt die Capsule stehen
        if (sbn.key !in AppPreferences.hiddenKeys) LiveUpdateManager.cancelMirror(this, sbn.key)
        scheduleSweep(500)
    }

    private fun isOngoingMedia(sbn: StatusBarNotification): Boolean {
        return sbn.notification?.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
    }

    companion object {
        private const val TAG = "LiveSyncNL"
        private const val SWEEP_MS = 3_000L
        private const val HIDE_DELAY_MS = 4_000L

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
