package de.quadled.nowbar.livesync.core

import android.app.Notification
import android.app.Person
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Icon
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap

/** Baut das Icon so nach, wie Android es bei der Original-Benachrichtigung zeigt. */
object SourceIcon {
    private const val SIZE = 192
    private const val BADGE = 84f
    private const val GAP = 6f

    /** Chats: Profilbild mit kleinem App-Logo. Alles andere: das App-Icon. */
    fun build(ctx: Context, original: Notification, appIcon: Bitmap): Bitmap {
        val avatar = avatarIcon(original)?.let { icon ->
            runCatching { icon.loadDrawable(ctx)?.toBitmap(SIZE, SIZE) }.getOrNull()
        } ?: return appIcon

        val result = createBitmap(SIZE, SIZE)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val big = SIZE - 12f
        drawRounded(canvas, avatar, 0f, 0f, big, paint)

        val pos = SIZE - BADGE
        val erase = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        val radius = (BADGE + 2 * GAP) * 0.36f
        canvas.drawRoundRect(
            pos - GAP, pos - GAP, SIZE + GAP, SIZE + GAP, radius, radius, erase
        )
        drawRounded(canvas, appIcon, pos, pos, BADGE, paint)
        return result
    }

    private fun drawRounded(c: Canvas, bmp: Bitmap, x: Float, y: Float, size: Float, paint: Paint) {
        val layer = c.saveLayer(x, y, x + size, y + size, null)
        val radius = size * 0.36f
        c.drawPath(
            Path().apply { addRoundRect(x, y, x + size, y + size, radius, radius, Path.Direction.CW) },
            Paint(Paint.ANTI_ALIAS_FLAG)
        )
        val inside = Paint(paint).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) }
        c.drawBitmap(bmp, null, android.graphics.RectF(x, y, x + size, y + size), inside)
        c.restoreToCount(layer)
    }

    private fun avatarIcon(n: Notification): Icon? = runCatching {
        val extras = n.extras
        extras.getParcelable("android.conversationIcon", Icon::class.java)
            ?: extras.getParcelableArray(Notification.EXTRA_MESSAGES, android.os.Parcelable::class.java)
                ?.let { Notification.MessagingStyle.Message.getMessagesFromBundleArray(it) }
                ?.lastOrNull { it.senderPerson?.icon != null }?.senderPerson?.icon
            ?: extras.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST, Person::class.java)
                ?.firstNotNullOfOrNull { it.icon }
    }.getOrNull()
}
