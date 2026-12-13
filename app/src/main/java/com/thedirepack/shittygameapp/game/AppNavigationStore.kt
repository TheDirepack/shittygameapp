package com.thedirepack.shittygameapp.game

import android.content.Context

/** Persists which playable mode screen was active so process recreation returns to it. */
class AppNavigationStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadActiveMode(): PlayableMode? =
        PlayableMode.fromId(prefs.getString(KEY_ACTIVE_MODE, null))

    fun saveActiveMode(mode: PlayableMode?) {
        val editor = prefs.edit()
        if (mode == null) editor.remove(KEY_ACTIVE_MODE) else editor.putString(KEY_ACTIVE_MODE, mode.id)
        editor.apply()
    }

    private companion object {
        const val PREFS_NAME = "app_navigation"
        const val KEY_ACTIVE_MODE = "active_mode_id"
    }
}
