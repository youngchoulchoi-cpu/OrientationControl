package com.example.orientationcontrol

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: each tap moves to the next notification button mode. */
class OrientationTileService : TileService() {

    override fun onStartListening() = render()

    override fun onClick() {
        val prefs = Prefs(this)
        val modes = prefs.buttons.ifEmpty { OrientationMode.entries }
        val next = modes[(modes.indexOf(prefs.mode) + 1) % modes.size]

        val applied = Controller.canOverlay(this) &&
            runCatching { Controller.apply(this, next) }.getOrDefault(false)
        if (!applied) openActivity(next)
        render()
    }

    // Fallback when a background service start is refused: go through a (briefly) visible activity.
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openActivity(mode: OrientationMode) {
        val intent = Intent(this, ModeShortcutActivity::class.java)
            .putExtra(ModeShortcutActivity.EXTRA_MODE, mode.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 1, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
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
        fun refresh(context: Context) = runCatching {
            requestListeningState(context, ComponentName(context, OrientationTileService::class.java))
        }
    }
}
