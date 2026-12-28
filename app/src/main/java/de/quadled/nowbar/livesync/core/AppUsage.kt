package de.quadled.nowbar.livesync.core

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

/** Welche Apps wurden zuletzt geoeffnet? Braucht den Nutzungsdatenzugriff. */
object AppUsage {
    fun isAllowed(ctx: Context): Boolean =
        ctx.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
        ) == AppOpsManager.MODE_ALLOWED

    /** Paket -> letzter Zeitpunkt, an dem es in den Vordergrund kam. */
    fun openedSince(ctx: Context, since: Long?): Map<String, Long> {
        if (since == null || !isAllowed(ctx)) return emptyMap()
        val events = ctx.getSystemService(UsageStatsManager::class.java)
            .queryEvents(since, System.currentTimeMillis()) ?: return emptyMap()
        val result = HashMap<String, Long>()
        val event = UsageEvents.Event()
        while (events.getNextEvent(event)) {
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                result[event.packageName] = event.timeStamp
            }
        }
        return result
    }
}
