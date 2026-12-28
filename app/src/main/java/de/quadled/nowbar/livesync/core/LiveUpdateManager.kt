package de.quadled.nowbar.livesync.core

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import de.quadled.nowbar.livesync.CapsuleClickActivity
import de.quadled.nowbar.livesync.LiveSyncApp
import de.quadled.nowbar.livesync.MainActivity
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.receiver.CapsuleDeleteReceiver

/**
 * Baut die gespiegelten Capsules. Der Key der Original-Notification ist zugleich
 * der Tag der Capsule, dadurch sind beide eindeutig verknuepft.
 */
object LiveUpdateManager {

    private const val MIRROR_ID = 4001

    private const val CHIP_MAX = 9
    private const val TEST_ID = 4002

    /**
     * Bittet Android 16, die Notification als Live Update anzuzeigen.
     *
     * Der Samsung-Schluessel "automation" sorgt ab One UI 8.5 dafuer, dass die Now Bar
     * normale Android-Live-Updates beachtet. "ongoingActivityNoti.style" absichtlich NICHT
     * setzen, sonst gilt wieder Samsungs feste App-Liste.
     */
    fun promotedExtras(chipText: String? = null) = Bundle().apply {
        putBoolean("android.requestPromotedOngoing", true)
        if (!SamsungNowBar.enabled) putBoolean("android.ongoingActivityNoti.automation", true)
        if (!chipText.isNullOrBlank()) putString("android.shortCriticalText", chipText)
    }

    /** Extras fuer LiveSyncs eigene Capsules (Taschenlampe, Netzwerk, Test). */
    fun ownExtras(
        ctx: Context, title: String, text: String, chip: String,
        iconRes: Int, color: Int, hasActions: Boolean = false
    ) = promotedExtras(chip).apply {
        if (SamsungNowBar.enabled) {
            putAll(
                SamsungNowBar.extras(
                    title, text, chip, color, Icon.createWithResource(ctx, iconRes), hasActions
                )
            )
        }
    }

    fun postTest(ctx: Context) {
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(ctx, LiveSyncApp.CHANNEL_MIRROR)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(ctx.getString(R.string.test_title))
            .setContentText(ctx.getString(R.string.test_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setTimeoutAfter(30_000)
            .setColor(0xFF3B6EFF.toInt())
            .addExtras(
                ownExtras(
                    ctx, ctx.getString(R.string.test_title), ctx.getString(R.string.test_text),
                    "Test", R.drawable.ic_tile, 0xFF3B6EFF.toInt()
                )
            )
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(TEST_ID, notification)
    }

    /** null = die Test-Notification kam gar nicht an. */
    fun isTestPromoted(ctx: Context): Boolean? =
        ctx.getSystemService(NotificationManager::class.java).activeNotifications
            .firstOrNull { it.id == TEST_ID }
            ?.let { it.notification.flags and Notification.FLAG_PROMOTED_ONGOING != 0 }

    fun mirrorFromNotification(ctx: Context, sbn: StatusBarNotification) {
        val original = sbn.notification ?: return
        val extras = original.extras

        val appName = appName(ctx, sbn.packageName)
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: appName
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        // data macht die PendingIntents pro Notification eindeutig
        val uri = Uri.fromParts("livesync", sbn.key, null)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val wrappedClick = openAndDismiss(ctx, sbn, original.contentIntent, "tap")
        val wrappedDelete = PendingIntent.getBroadcast(
            ctx, 0,
            Intent(ctx, CapsuleDeleteReceiver::class.java).apply {
                data = uri
                putExtra(CapsuleDeleteReceiver.EXTRA_KEY, sbn.key)
            },
            flags
        )

        val builder = NotificationCompat.Builder(ctx, LiveSyncApp.CHANNEL_MIRROR)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(wrappedClick)
            .setDeleteIntent(wrappedDelete)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addExtras(promotedExtras(chipText(appName)))
            .setSubText(appName)
            // Das Popup kommt schon von der Original-App, die Capsule bleibt still
            .setGroup("mirror:" + sbn.key)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .setShowWhen(true)
            .setWhen(sbn.postTime)

        // Kleines Icon der Original-App, damit man in der Statusleiste sieht, woher es kommt
        runCatching { original.smallIcon?.let { IconCompat.createFromIcon(ctx, it) } }
            .getOrNull()?.let { builder.setSmallIcon(it) }

        val appIcon = runCatching {
            iconToBitmap(ctx.packageManager.getApplicationIcon(sbn.packageName))
        }.getOrNull()
        original.getLargeIcon()?.let { builder.setLargeIcon(it) }
        // Samsungs Karte zeigt das kleine Icon in Farbe, also dasselbe Bild wie beim Original.
        // Neben der Uhr bleibt das einfarbige Symbol (chipIcon).
        if (SamsungNowBar.enabled && appIcon != null) {
            runCatching { SourceIcon.build(ctx, original, appIcon) }.getOrNull()
                ?.let { builder.setSmallIcon(IconCompat.createWithBitmap(it)) }
        }
        // Hintergrund des kleinen Icons in der Farbe der App
        val color = appIcon?.let { SamsungNowBar.colorOf(it) } ?: Color.DKGRAY
        builder.setColor(color)

        // Knoepfe der Original-App mitnehmen, z.B. "Antworten" und "Als gelesen markieren"
        val actions = original.actions.orEmpty().mapNotNull {
            runCatching { NotificationCompat.Action.Builder.fromAndroidAction(it).build() }.getOrNull()
        }.mapIndexed { index, action ->
            // Knoepfe, die eine App oeffnen ("Ansehen"), raeumen danach ebenfalls auf.
            // "Antworten" und Knoepfe im Hintergrund bleiben unveraendert.
            val target = action.actionIntent
            if (target != null && target.isActivity && action.remoteInputs.isNullOrEmpty()) {
                NotificationCompat.Action.Builder(
                    action.iconCompat, action.title, openAndDismiss(ctx, sbn, target, "action$index")
                ).build()
            } else action
        }
        actions.forEach { builder.addAction(it) }

        if (SamsungNowBar.enabled) {
            builder.addExtras(
                SamsungNowBar.extras(
                    title = title,
                    text = text,
                    chip = chipText(appName),
                    color = color,
                    icon = original.smallIcon,
                    hasActions = actions.isNotEmpty()
                )
            )
        }

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(sbn.key, MIRROR_ID, builder.build())
    }

    /** Oeffnet das Ziel und entfernt danach Capsule und Original-Benachrichtigung. */
    private fun openAndDismiss(
        ctx: Context, sbn: StatusBarNotification, target: PendingIntent?, id: String
    ): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, CapsuleClickActivity::class.java).apply {
            data = Uri.fromParts("livesync", sbn.key, id) // eindeutig pro Knopf
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            putExtra(CapsuleClickActivity.EXTRA_KEY, sbn.key)
            putExtra(CapsuleClickActivity.EXTRA_PACKAGE, sbn.packageName)
            putExtra(CapsuleClickActivity.EXTRA_INTENT, target)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun appName(ctx: Context, pkg: String): String = runCatching {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    /** Ist der Text zu lang, zeigt Android neben der Uhr nur noch das Icon. */
    private fun chipText(name: String): String {
        val first = name.substringBefore(' ')
        return when {
            name.length <= CHIP_MAX -> name
            first.length in 3..CHIP_MAX -> first
            else -> name.take(CHIP_MAX - 1) + "…"
        }
    }

    /** Key des Originals -> Zeitpunkt, seit dem die Capsule angezeigt wird. */
    fun mirrored(ctx: Context): Map<String, Long> =
        ctx.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.id == MIRROR_ID }
            .mapNotNull { sbn -> sbn.tag?.let { it to sbn.postTime } }
            .toMap()

    fun cancelMirror(ctx: Context, key: String) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(key, MIRROR_ID)
    }

    private fun iconToBitmap(drawable: android.graphics.drawable.Drawable): android.graphics.Bitmap {
        val w = drawable.intrinsicWidth.coerceAtLeast(96)
        val h = drawable.intrinsicHeight.coerceAtLeast(96)
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bmp
    }
}
