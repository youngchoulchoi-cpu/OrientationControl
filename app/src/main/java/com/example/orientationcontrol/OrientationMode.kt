package com.example.orientationcontrol

import android.content.pm.ActivityInfo
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

enum class OrientationMode(
    val value: Int,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    SYSTEM(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, R.string.mode_system, R.drawable.ic_mode_system),
    AUTO(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR, R.string.mode_auto, R.drawable.ic_mode_auto),
    PORTRAIT(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, R.string.mode_portrait, R.drawable.ic_mode_portrait),
    LANDSCAPE(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, R.string.mode_landscape, R.drawable.ic_mode_landscape),
    REVERSE_PORTRAIT(ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT, R.string.mode_reverse_portrait, R.drawable.ic_mode_reverse_portrait),
    REVERSE_LANDSCAPE(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE, R.string.mode_reverse_landscape, R.drawable.ic_mode_reverse_landscape),
    SENSOR_PORTRAIT(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT, R.string.mode_sensor_portrait, R.drawable.ic_mode_sensor_portrait),
    SENSOR_LANDSCAPE(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, R.string.mode_sensor_landscape, R.drawable.ic_mode_sensor_landscape);

    companion object {
        val defaultButtons = setOf(SYSTEM, AUTO, PORTRAIT, LANDSCAPE, REVERSE_PORTRAIT, REVERSE_LANDSCAPE)
    }
}
