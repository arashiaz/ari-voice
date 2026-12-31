package com.arashiaz.arivoice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Floating edge button drawn with "display over other apps". Unlike accessibility, this permission
 * has a per-app settings page Android lets us open directly: the user sees one switch for AriVoice.
 * When the accessibility service is running it draws the button itself, so this service steps aside.
 */
class EdgeOverlayService : Service() {
    private var view: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!canDraw(this) || !QuickAccess.edgeEnabled(this) || VoiceAccessibilityService.active != null) {
            stopSelf(); return START_NOT_STICKY
        }
        startInForeground()
        show()
        return START_STICKY
    }

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.edge_channel), NotificationManager.IMPORTANCE_MIN))
        }
        val open = PendingIntent.getActivity(this, 0, QuickAccess.listenIntent(this),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.edge_notification))
            .setContentIntent(open).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else startForeground(1, notification)
    }

    private fun show() {
        if (view != null) return
        val density = resources.displayMetrics.density
        val handle = View(this).apply {
            background = GradientDrawable().apply { cornerRadius = 10 * density; setColor(0xCC3756B8.toInt()) }
            contentDescription = getString(R.string.edge_description)
            setOnClickListener { QuickAccess.startListening(this@EdgeOverlayService) }
        }
        val params = WindowManager.LayoutParams(
            (12 * density).toInt(), (88 * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        try {
            getSystemService(WindowManager::class.java).addView(handle, params)
            view = handle
        } catch (_: Exception) { stopSelf() }
    }

    override fun onDestroy() {
        view?.let { try { getSystemService(WindowManager::class.java).removeView(it) } catch (_: Exception) {} }
        view = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "edge"

        fun canDraw(context: Context) = Settings.canDrawOverlays(context)

        /** Opens AriVoice's own "display over other apps" switch, not a list of apps. */
        fun permissionIntent(context: Context) =
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

        fun sync(context: Context) {
            val intent = Intent(context, EdgeOverlayService::class.java)
            if (QuickAccess.edgeEnabled(context) && canDraw(context) && VoiceAccessibilityService.active == null) {
                try { context.startForegroundService(intent) } catch (_: Exception) {}
            } else context.stopService(intent)
        }
    }
}
