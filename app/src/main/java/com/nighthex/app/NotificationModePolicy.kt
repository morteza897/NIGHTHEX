package com.nighthex.app

import android.content.Context

internal object NotificationModePolicy {
    const val ALWAYS = "always"
    const val FOREGROUND_ONLY = "foreground_only"
    const val OFF = "off"
    private const val PREFS = "nighthex"
    private const val KEY_MODE = "notification_mode"

    fun normalize(value: String?): String = when (value) {
        FOREGROUND_ONLY -> FOREGROUND_ONLY
        OFF -> OFF
        else -> ALWAYS
    }

    fun read(context: Context): String = normalize(
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MODE, ALWAYS)
    )

    fun write(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODE, normalize(mode)).apply()
    }

    fun shouldDeliver(mode: String, appInForeground: Boolean): Boolean = when (normalize(mode)) {
        ALWAYS -> true
        FOREGROUND_ONLY -> appInForeground
        else -> false
    }
}
