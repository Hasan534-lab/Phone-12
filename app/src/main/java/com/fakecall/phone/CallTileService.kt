package com.fakecall.phone

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick-settings tile (next to Wi-Fi and Bluetooth) that starts the call. */
class CallTileService : TileService() {
    override fun onStartListening() {
        qsTile?.let {
            it.state = Tile.STATE_INACTIVE
            it.label = "Call"
            it.updateTile()
        }
    }

    override fun onClick() {
        CallWidget.start(this)
    }
}
