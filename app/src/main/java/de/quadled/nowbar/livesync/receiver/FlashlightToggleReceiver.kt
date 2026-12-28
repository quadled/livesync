package de.quadled.nowbar.livesync.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.quadled.nowbar.livesync.service.FlashlightService

/**
 * Wird vom Klick auf die Taschenlampen-Capsule in der Now Bar ausgeloest.
 * Toggelt das Licht aber laesst die Capsule stehen, damit man sie direkt wieder nutzen kann.
 */
class FlashlightToggleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        FlashlightService.toggle(context)
    }
}
