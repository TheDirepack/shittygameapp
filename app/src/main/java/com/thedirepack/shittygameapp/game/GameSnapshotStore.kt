package com.thedirepack.shittygameapp.game

import android.content.Context
import com.thedirepack.shittygameapp.core.GameSnapshot

/** SharedPreferences-backed local persistence for the single in-progress game snapshot. */
class GameSnapshotStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(snapshot: GameSnapshot) {
        prefs.edit().putString(KEY_SNAPSHOT, GameSnapshotCodec.encode(snapshot)).apply()
    }

    /** Returns null when nothing is saved or the saved payload is unreadable. */
    fun load(): GameSnapshot? =
        prefs.getString(KEY_SNAPSHOT, null)?.let { encoded ->
            runCatching { GameSnapshotCodec.decode(encoded) }.getOrNull()
        }

    fun clear() {
        prefs.edit().remove(KEY_SNAPSHOT).apply()
    }

    private companion object {
        const val PREFS_NAME = "ant_art_save"
        const val KEY_SNAPSHOT = "game_snapshot"
    }
}
