package com.example.orientationcontrol

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class Prefs(context: Context) {
    val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var mode: OrientationMode
        get() = runCatching { OrientationMode.valueOf(sp.getString(KEY_MODE, null)!!) }
            .getOrDefault(OrientationMode.SYSTEM)
        set(value) = sp.edit { putString(KEY_MODE, value.name) }

    var serviceEnabled: Boolean
        get() = sp.getBoolean(KEY_ENABLED, false)
        set(value) = sp.edit { putBoolean(KEY_ENABLED, value) }

    var startOnBoot: Boolean
        get() = sp.getBoolean(KEY_BOOT, true)
        set(value) = sp.edit { putBoolean(KEY_BOOT, value) }

    /** Buttons shown in the notification panel, always in enum order. */
    var buttons: List<OrientationMode>
        get() {
            val saved = sp.getStringSet(KEY_BUTTONS, null)
                ?: return OrientationMode.entries.filter { it in OrientationMode.defaultButtons }
            return OrientationMode.entries.filter { it.name in saved }
        }
        set(value) = sp.edit { putStringSet(KEY_BUTTONS, value.map { it.name }.toSet()) }

    companion object {
        private const val KEY_MODE = "mode"
        private const val KEY_ENABLED = "service_enabled"
        private const val KEY_BOOT = "start_on_boot"
        private const val KEY_BUTTONS = "buttons"
    }
}
