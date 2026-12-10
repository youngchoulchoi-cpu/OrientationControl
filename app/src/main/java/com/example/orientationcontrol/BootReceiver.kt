package com.example.orientationcontrol

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = Prefs(context)
        if (prefs.serviceEnabled && prefs.startOnBoot && Settings.canDrawOverlays(context)) {
            OrientationService.start(context)
        }
    }
}
