package com.nexus.executor.overlay

import android.content.Context

/**
 * Persistence for the overlay: enabled flag, ball position and the last Roblox
 * window class name (shown in Settings so the match detection can be tuned).
 */
class OverlayPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("nexus_overlay", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    var showInMenu: Boolean
        get() = prefs.getBoolean(KEY_SHOW_IN_MENU, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_IN_MENU, value).apply()

    var ballX: Int
        get() = prefs.getInt(KEY_BALL_X, -1)
        set(value) = prefs.edit().putInt(KEY_BALL_X, value).apply()

    var ballY: Int
        get() = prefs.getInt(KEY_BALL_Y, -1)
        set(value) = prefs.edit().putInt(KEY_BALL_Y, value).apply()

    var lastRobloxWindow: String?
        get() = prefs.getString(KEY_LAST_WINDOW, null)
        set(value) = prefs.edit().putString(KEY_LAST_WINDOW, value).apply()

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_SHOW_IN_MENU = "show_in_menu"
        const val KEY_BALL_X = "ball_x"
        const val KEY_BALL_Y = "ball_y"
        const val KEY_LAST_WINDOW = "last_roblox_window"
    }
}
