package de.quadled.nowbar.livesync.core

import android.content.Context
import android.content.SharedPreferences

/**
 * Simple SharedPreferences-Wrapper fuer Einstellungen der App.
 * - masterEnabled: Haupt-Toggle (Quick Settings Tile / UI Schalter)
 * - allowedPackages: Whitelist der Apps deren Notifications gespiegelt werden
 * - flashlightEnabled / networkSpeedEnabled: Eigene Capsules
 * - otpCopyEnabled: OTP-Codes automatisch kopieren
 */
object AppPreferences {

    private const val FILE = "livesync_prefs"

    private const val KEY_MASTER = "master_enabled"
    private const val KEY_WHITELIST = "allowed_packages"
    private const val KEY_FLASHLIGHT = "flashlight_enabled"
    private const val KEY_NETSPEED = "netspeed_enabled"
    private const val KEY_OTP = "otp_copy_enabled"

    private lateinit var prefs: SharedPreferences

    fun init(ctx: Context) {
        prefs = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    var masterEnabled: Boolean
        get() = prefs.getBoolean(KEY_MASTER, true)
        set(value) = prefs.edit().putBoolean(KEY_MASTER, value).apply()

    var allowedPackages: Set<String>
        get() = prefs.getStringSet(KEY_WHITELIST, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_WHITELIST, value).apply()

    fun isAppAllowed(pkg: String): Boolean = allowedPackages.contains(pkg)

    fun toggleApp(pkg: String, enabled: Boolean) {
        val set = allowedPackages.toMutableSet()
        if (enabled) set.add(pkg) else set.remove(pkg)
        allowedPackages = set
    }

    /** Original nach kurzer Zeit entfernen, nur die Capsule bleibt. */
    var hideOriginal: Boolean
        get() = prefs.getBoolean("hide_original", false)
        set(value) = prefs.edit().putBoolean("hide_original", value).apply()

    /** Keys der Originale, die LiveSync selbst entfernt hat. Gespeichert, damit deren
     *  Capsules auch einen Neustart der App ueberleben. */
    var hiddenKeys: Set<String>
        get() = prefs.getStringSet("hidden_keys", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("hidden_keys", value).apply()

    var flashlightEnabled: Boolean
        get() = prefs.getBoolean(KEY_FLASHLIGHT, false)
        set(value) = prefs.edit().putBoolean(KEY_FLASHLIGHT, value).apply()

    var networkSpeedEnabled: Boolean
        get() = prefs.getBoolean(KEY_NETSPEED, false)
        set(value) = prefs.edit().putBoolean(KEY_NETSPEED, value).apply()

    var otpCopyEnabled: Boolean
        get() = prefs.getBoolean(KEY_OTP, true)
        set(value) = prefs.edit().putBoolean(KEY_OTP, value).apply()
}
