package de.quadled.nowbar.livesync

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import de.quadled.nowbar.livesync.core.AppPreferences
import de.quadled.nowbar.livesync.service.FlashlightService
import de.quadled.nowbar.livesync.service.LiveSyncNotificationListener
import de.quadled.nowbar.livesync.service.NetworkSpeedService
import de.quadled.nowbar.livesync.ui.AppNavHost
import de.quadled.nowbar.livesync.ui.theme.LiveSyncTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        // Nach einem Update oder Neustart laufen die eigenen Capsules sonst nicht weiter
        if (AppPreferences.flashlightEnabled) FlashlightService.start(this, turnOn = false)
        if (AppPreferences.networkSpeedEnabled) NetworkSpeedService.start(this)

        setContent {
            LiveSyncTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavHost(
                        onOpenListenerSettings = ::openListenerSettings,
                        isListenerEnabled = ::isNotificationListenerEnabled
                    )
                }
            }
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?: return false
        val component = ComponentName(this, LiveSyncNotificationListener::class.java)
        return flat.split(":").any { it.equals(component.flattenToString(), ignoreCase = true) }
    }

    private fun openListenerSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}
