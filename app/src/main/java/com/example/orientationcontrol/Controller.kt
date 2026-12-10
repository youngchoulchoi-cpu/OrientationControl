package com.example.orientationcontrol

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object Controller {

    fun canOverlay(context: Context) = Settings.canDrawOverlays(context)

    /** Saves the mode and applies it immediately. Returns false if the overlay permission is missing. */
    fun apply(context: Context, mode: OrientationMode): Boolean {
        Prefs(context).mode = mode
        if (!canOverlay(context)) return false
        OrientationService.setMode(context, mode)
        return true
    }

    fun overlaySettingsIntent(context: Context) = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
