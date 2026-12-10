package com.example.orientationcontrol

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class OrientationService : Service() {

    private val windowManager by lazy { getSystemService(WindowManager::class.java) }
    private var overlay: View? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // DEFAULT importance (without sound): LOW/silent notifications are collapsed and hide the buttons.
        val channel = NotificationChannel(
            CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        getSystemService(NotificationManager::class.java).apply {
            deleteNotificationChannel("orientation_panel")
            createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = Prefs(this)

        if (intent?.action == ACTION_STOP) {
            prefs.serviceEnabled = false
            handler.removeCallbacksAndMessages(null)
            removeOverlay()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            OrientationTileService.refresh(this)
            return START_NOT_STICKY
        }

        intent?.getStringExtra(EXTRA_MODE)?.let { name ->
            runCatching { OrientationMode.valueOf(name) }.onSuccess { prefs.mode = it }
        }
        prefs.serviceEnabled = true

        val mode = prefs.mode
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(mode),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
        applyMode(mode)
        scheduleReapply(mode)
        OrientationTileService.refresh(this)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeOverlay()
        super.onDestroy()
    }

    // A zero-size overlay window with a fixed screenOrientation forces the whole display.
    private fun applyMode(mode: OrientationMode) {
        if (mode == OrientationMode.SYSTEM || !Settings.canDrawOverlays(this)) {
            removeOverlay()
            return
        }
        // 1x1 transparent window: zero-size windows get no surface on newer Android and are ignored.
        val params = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            screenOrientation = mode.value
        }

        // Add the new window before removing the old one so the display never falls back in between.
        // Re-adding (not updating) makes every Android version re-evaluate the orientation.
        val view = View(this)
        windowManager.addView(view, params)
        overlay?.let { runCatching { windowManager.removeView(it) } }
        overlay = view
    }

    // Changes made during an app-switch animation can be dropped on Android 14+; apply again once it settles.
    private fun scheduleReapply(mode: OrientationMode) {
        handler.removeCallbacksAndMessages(null)
        for (delay in longArrayOf(700, 2000)) {
            handler.postDelayed({ if (Prefs(this).mode == mode) applyMode(mode) }, delay)
        }
    }

    private fun removeOverlay() {
        overlay?.let { runCatching { windowManager.removeView(it) } }
        overlay = null
    }

    private fun buildNotification(current: OrientationMode): Notification {
        val panel = RemoteViews(packageName, R.layout.notification_panel)
        panel.removeAllViews(R.id.container)
        Prefs(this).buttons.forEach { mode ->
            val button = RemoteViews(packageName, R.layout.notification_button)
            button.setImageViewResource(R.id.icon, mode.icon)
            button.setContentDescription(R.id.icon, getString(mode.label))
            button.setInt(
                R.id.button, "setBackgroundResource",
                if (mode == current) R.drawable.bg_button_selected else 0
            )
            button.setOnClickPendingIntent(R.id.button, modePendingIntent(this, mode))
            panel.addView(R.id.container, button)
        }

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(current.icon)
            .setContentTitle(getString(current.label))
            .setCustomContentView(panel)
            .setCustomBigContentView(panel)
            .setCustomHeadsUpContentView(panel)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "orientation_panel_v2"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "stop"
        private const val EXTRA_MODE = "mode"

        fun start(context: Context) =
            ContextCompat.startForegroundService(context, Intent(context, OrientationService::class.java))

        fun setMode(context: Context, mode: OrientationMode) =
            ContextCompat.startForegroundService(context, modeIntent(context, mode))

        fun stop(context: Context) {
            context.startService(
                Intent(context, OrientationService::class.java).setAction(ACTION_STOP)
            )
        }

        private fun modeIntent(context: Context, mode: OrientationMode) =
            Intent(context, OrientationService::class.java).putExtra(EXTRA_MODE, mode.name)

        private fun modePendingIntent(context: Context, mode: OrientationMode) =
            PendingIntent.getForegroundService(
                context, mode.ordinal + 100, modeIntent(context, mode),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
    }
}
