package com.arashiaz.arivoice

/**
 * Same assistant as MainActivity, shown as a small sheet over whatever app is open. Started by the
 * edge button, the Quick Settings tile and the widget; closes itself when the command is done, so
 * the user stays where they were (and a screenshot captures that app, not AriVoice).
 */
class QuickVoiceActivity : MainActivity() {
    override val quickMode: Boolean get() = true
}
