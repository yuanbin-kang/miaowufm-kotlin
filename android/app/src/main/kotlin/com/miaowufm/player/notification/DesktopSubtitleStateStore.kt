package com.miaowufm.player.notification

import android.content.Context
import android.content.Intent

object DesktopSubtitleStateStore {
    const val ACTION_STATE_CHANGED = "com.miaowufm.player.action.DESKTOP_SUBTITLE_STATE_CHANGED"
    private const val PREFS = "miaowufm_desktop_subtitle_state"
    private const val KEY_ENABLED = "enabled"

    fun isEnabled(context: Context): Boolean {
        return context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        val app = context.applicationContext
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply()
        app.sendBroadcast(
            Intent(ACTION_STATE_CHANGED)
                .setPackage(app.packageName)
                .putExtra(KEY_ENABLED, enabled)
        )
    }
}
