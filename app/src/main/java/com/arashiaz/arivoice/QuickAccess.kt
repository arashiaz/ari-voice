package com.arashiaz.arivoice

import android.content.Context
import android.content.Intent

/** Shared entry points: Quick Settings tile, home-screen widget and the floating edge button. */
object QuickAccess {
    const val PREFS = "quick_access"
    const val KEY_EDGE = "edge_button"

    fun edgeEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_EDGE, false)

    fun setEdgeEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_EDGE, enabled).apply()
        VoiceAccessibilityService.active?.updateEdgeButton()
        EdgeOverlayService.sync(context)
        VoiceWidgetProvider.refresh(context)
    }

    /** "On" is only claimed when something can really draw the button. */
    fun edgeLabel(context: Context): Int = when {
        !edgeEnabled(context) -> R.string.edge_off
        VoiceAccessibilityService.active == null && !EdgeOverlayService.canDraw(context) -> R.string.edge_waiting
        else -> R.string.edge_on
    }

    fun listenIntent(context: Context): Intent = Intent(context, QuickVoiceActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_AUTO_LISTEN, true)
    }

    fun startListening(context: Context) = context.startActivity(listenIntent(context))
}
