package com.example.orientationcontrol

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: each tap moves to the next notification button mode. */
class OrientationTileService : TileService() {

    override fun onStartListening() = render()

    override fun onClick() {
        if (!Settings.canDrawOverlays(this)) return
        val prefs = Prefs(this)
        val modes = prefs.buttons.ifEmpty { OrientationMode.entries }
        val next = modes[(modes.indexOf(prefs.mode) + 1) % modes.size]
        prefs.mode = next
        runCatching { OrientationService.setMode(this, next) }
        render()
    }

    private fun render() {
        val tile = qsTile ?: return
        val prefs = Prefs(this)
        val mode = prefs.mode
        tile.label = getString(mode.label)
        tile.icon = Icon.createWithResource(this, mode.icon)
        tile.state = if (prefs.serviceEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    companion object {
        fun refresh(context: Context) = requestListeningState(
            context, ComponentName(context, OrientationTileService::class.java)
        )
    }
}
