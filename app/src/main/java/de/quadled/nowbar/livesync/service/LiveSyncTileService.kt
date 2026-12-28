package de.quadled.nowbar.livesync.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import de.quadled.nowbar.livesync.R
import de.quadled.nowbar.livesync.core.AppPreferences

/**
 * Quick Settings Tile zum schnellen Ein-/Ausschalten von LiveSync.
 */
class LiveSyncTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        AppPreferences.masterEnabled = !AppPreferences.masterEnabled
        if (AppPreferences.masterEnabled) {
            KeepAliveService.start(this)
        } else {
            KeepAliveService.stop(this)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val t = qsTile ?: return
        val on = AppPreferences.masterEnabled
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = getString(if (on) R.string.tile_label_on else R.string.tile_label_off)
        t.updateTile()
    }
}
