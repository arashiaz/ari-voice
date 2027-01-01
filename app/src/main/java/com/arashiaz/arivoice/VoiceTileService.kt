package com.arashiaz.arivoice

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.TileService

/** Quick Settings entry point so an in-app voice command can return to the previous app. */
class VoiceTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val intent = QuickAccess.listenIntent(this)
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
