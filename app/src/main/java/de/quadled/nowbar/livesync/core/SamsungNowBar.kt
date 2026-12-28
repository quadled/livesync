package de.quadled.nowbar.livesync.core

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Bundle
import androidx.core.graphics.ColorUtils
import de.quadled.nowbar.livesync.BuildConfig

/**
 * Samsungs eigene Now-Bar-Schnittstelle (farbige Pille, Karte, Sperrbildschirm).
 * One UI beachtet sie nur bei Paketnamen von Samsungs Liste, deshalb ist sie
 * nur in der Samsung-Version aktiv.
 */
object SamsungNowBar {
    val enabled: Boolean = BuildConfig.SAMSUNG_BRIDGE

    private const val P = "android.ongoingActivityNoti."

    fun extras(
        title: String,
        text: String,
        chip: String,
        color: Int,
        icon: Icon?,
        hasActions: Boolean
    ) = Bundle().apply {
        putInt(P + "style", 1)
        // Zeigt das kleine Icon (z.B. Snapchat-Geist) statt des LiveSync-Logos
        putBoolean("android.showSmallIcon", true)
        putCharSequence(P + "primaryInfo", title)
        if (text.isNotBlank()) putCharSequence(P + "secondaryInfo", text)
        putCharSequence(P + "chipExpandedText", chip)
        putInt(P + "chipBgColor", color)
        putCharSequence(P + "nowbarPrimaryInfo", title)
        if (text.isNotBlank()) putCharSequence(P + "nowbarSecondaryInfo", text)
        if (icon != null) {
            putParcelable(P + "chipIcon", icon)
            putParcelable(P + "nowbarIcon", icon)
        }
        if (hasActions) {
            putInt(P + "actionType", 1)
            putInt(P + "actionPrimarySet", 0)
        }
    }

    /** Hauptfarbe des App-Icons, dunkel genug fuer weisse Schrift. */
    fun colorOf(icon: Bitmap): Int {
        val small = Bitmap.createScaledBitmap(icon, 24, 24, true)
        val hsv = FloatArray(3)
        var r = 0f; var g = 0f; var b = 0f; var sum = 0f
        for (y in 0 until 24) for (x in 0 until 24) {
            val c = small.getPixel(x, y)
            if (Color.alpha(c) < 200) continue
            Color.colorToHSV(c, hsv)
            val weight = hsv[1] * hsv[2] + 0.01f // kraeftige Farben zaehlen mehr
            r += Color.red(c) * weight; g += Color.green(c) * weight; b += Color.blue(c) * weight
            sum += weight
        }
        if (sum == 0f) return Color.DKGRAY
        return readable(Color.rgb((r / sum).toInt(), (g / sum).toInt(), (b / sum).toInt()))
    }

    private fun readable(color: Int): Int {
        var c = color
        repeat(12) {
            if (ColorUtils.calculateContrast(Color.WHITE, c) >= 3.0) return c
            c = ColorUtils.blendARGB(c, Color.BLACK, 0.12f)
        }
        return c
    }
}
