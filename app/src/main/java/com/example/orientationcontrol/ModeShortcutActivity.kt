package com.example.orientationcontrol

import android.app.Activity
import android.os.Bundle

/** Invisible activity used by app shortcuts and the QS tile fallback: applies a mode and closes. */
class ModeShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra(EXTRA_MODE)
            ?.let { runCatching { OrientationMode.valueOf(it) }.getOrNull() }

        when {
            mode == null -> Unit
            !Controller.canOverlay(this) -> {
                Prefs(this).mode = mode
                startActivity(Controller.overlaySettingsIntent(this))
            }
            else -> Controller.apply(this, mode)
        }
        finish()
    }

    companion object {
        const val EXTRA_MODE = "mode"
    }
}
