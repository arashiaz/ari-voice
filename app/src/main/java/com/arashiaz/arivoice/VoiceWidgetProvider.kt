package com.arashiaz.arivoice

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widget: one tap to speak, one tap to show or hide the floating edge button. */
class VoiceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_EDGE) {
            QuickAccess.setEdgeEnabled(context, !QuickAccess.edgeEnabled(context))
        }
    }

    companion object {
        const val ACTION_TOGGLE_EDGE = "com.arashiaz.arivoice.action.TOGGLE_EDGE"

        fun views(context: Context): RemoteViews = RemoteViews(context.packageName, R.layout.widget_voice).apply {
            setOnClickPendingIntent(R.id.widgetMic, PendingIntent.getActivity(context, 1,
                QuickAccess.listenIntent(context), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            val toggle = Intent(context, VoiceWidgetProvider::class.java).setAction(ACTION_TOGGLE_EDGE)
            setOnClickPendingIntent(R.id.widgetEdge, PendingIntent.getBroadcast(context, 2,
                toggle, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            setTextViewText(R.id.widgetEdge, context.getString(
                if (QuickAccess.edgeEnabled(context)) R.string.edge_on else R.string.edge_off))
        }

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VoiceWidgetProvider::class.java))
            ids.forEach { manager.updateAppWidget(it, views(context)) }
        }
    }
}
