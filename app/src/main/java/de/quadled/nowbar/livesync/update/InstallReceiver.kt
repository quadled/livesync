package de.quadled.nowbar.livesync.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller

/** Bekommt vom System den Status der Update-Installation. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    ?: return Updater.onInstallFailed("Installation konnte nicht gestartet werden")
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED ->
                Updater.onInstallFailed("Installation abgebrochen")
            PackageInstaller.STATUS_FAILURE_CONFLICT ->
                Updater.onInstallFailed("Signatur passt nicht. LiveSync bitte einmal neu installieren.")
            else -> Updater.onInstallFailed(
                "Installation fehlgeschlagen: " +
                    intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
            )
        }
    }
}
