package de.quadled.nowbar.livesync

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import de.quadled.nowbar.livesync.core.AppPreferences

class LiveSyncApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppPreferences.init(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Kanal fuer gespiegelte Notifications (Now Bar Capsules)
        val mirrorChannel = NotificationChannel(
            CHANNEL_MIRROR,
            getString(R.string.channel_mirror_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_mirror_desc)
            setShowBadge(false)
        }

        // Kanal fuer eigene Capsules (Flashlight, Netzwerk-Speed)
        val ownChannel = NotificationChannel(
            CHANNEL_OWN,
            getString(R.string.channel_own_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_own_desc)
            setShowBadge(false)
        }

        // Kanal fuer den Keep-Alive-Service
        val keepAliveChannel = NotificationChannel(
            CHANNEL_KEEP_ALIVE,
            getString(R.string.channel_keepalive_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = getString(R.string.channel_keepalive_desc)
            setShowBadge(false)
        }

        nm.createNotificationChannels(listOf(mirrorChannel, ownChannel, keepAliveChannel))
    }

    companion object {
        lateinit var instance: LiveSyncApp
            private set

        const val CHANNEL_MIRROR = "livesync_mirror"
        const val CHANNEL_OWN = "livesync_own"
        const val CHANNEL_KEEP_ALIVE = "livesync_keepalive"
    }
}
