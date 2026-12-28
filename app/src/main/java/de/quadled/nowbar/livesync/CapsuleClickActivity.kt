package de.quadled.nowbar.livesync

import android.app.Activity
import android.app.ActivityOptions
import android.app.PendingIntent
import android.os.Bundle
import android.util.Log
import de.quadled.nowbar.livesync.core.LiveUpdateManager
import de.quadled.nowbar.livesync.service.LiveSyncNotificationListener

/**
 * Unsichtbare Activity fuer den Capsule-Klick.
 *
 * Muss eine Activity sein: Seit Android 12 duerfen BroadcastReceiver und Services
 * nach einem Notification-Klick keine Apps mehr oeffnen (Trampolin-Sperre).
 */
class CapsuleClickActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val key = intent.getStringExtra(EXTRA_KEY)
        val pkg = intent.getStringExtra(EXTRA_PACKAGE)
        val original = intent.getParcelableExtra(EXTRA_INTENT, PendingIntent::class.java)

        val opened = openOriginal(original) || openApp(pkg)
        if (opened && key != null && !LiveSyncNotificationListener.isPersistent(key)) {
            LiveUpdateManager.cancelMirror(this, key)
            LiveSyncNotificationListener.dismissOriginal(key)
        }
        finish()
    }

    private fun openOriginal(original: PendingIntent?): Boolean {
        original ?: return false
        return try {
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                ).toBundle()
            if (original.isActivity) {
                startIntentSender(original.intentSender, null, 0, 0, 0, options)
            } else {
                original.send(this, 0, null, null, null, null, options)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Original-Intent fehlgeschlagen, oeffne App direkt", e)
            false
        }
    }

    private fun openApp(pkg: String?): Boolean {
        val launch = pkg?.let { packageManager.getLaunchIntentForPackage(it) } ?: return false
        return try {
            startActivity(launch)
            true
        } catch (e: Exception) {
            Log.e(TAG, "App $pkg konnte nicht geoeffnet werden", e)
            false
        }
    }

    companion object {
        const val EXTRA_KEY = "key"
        const val EXTRA_PACKAGE = "package"
        const val EXTRA_INTENT = "original_intent"
        private const val TAG = "CapsuleClick"
    }
}
