package de.quadled.nowbar.livesync.receiver

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.service.notification.StatusBarNotification
import android.widget.Toast

/**
 * Erkennt OTP-Codes (4-8-stellige Zahlen) in eingehenden Notifications und
 * kopiert sie automatisch in die Zwischenablage.
 */
class OtpCopyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Reserviert fuer manuelle Aktionen aus Notifications
    }

    companion object {
        private val OTP_REGEX = Regex("""(?<![\d])(\d{4,8})(?![\d])""")

        fun maybeCopyOtp(ctx: Context, sbn: StatusBarNotification) {
            val extras = sbn.notification?.extras ?: return
            val text = buildString {
                append(extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty())
                append(' ')
                append(extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty())
                append(' ')
                append(extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty())
            }
            // Heuristik: Wort "Code", "OTP", "Verifizier", "Bestaetigung" o.ae. im Text
            val looksLikeOtp = text.contains("code", ignoreCase = true)
                || text.contains("otp", ignoreCase = true)
                || text.contains("verifizier", ignoreCase = true)
                || text.contains("best\u00e4tigung", ignoreCase = true)
                || text.contains("bestatigung", ignoreCase = true)
                || text.contains("pin", ignoreCase = true)
            if (!looksLikeOtp) return

            val match = OTP_REGEX.find(text) ?: return
            val code = match.value

            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("OTP", code))
            Toast.makeText(ctx, "Code $code kopiert", Toast.LENGTH_SHORT).show()
        }
    }
}
