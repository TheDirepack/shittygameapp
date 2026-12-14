package com.thedirepack.shittygameapp.game

import android.content.Context

/** Lightweight per-mode progress summary displayed in the Mode Hub. */
data class ModeProgress(
    val currentLevel: Int = 0,
    val bestLevel: Int = 0,
    val wins: Int = 0,
    val bestScore: Long = 0L,
    val totalStars: Int = 0,
)

/**
 * Single canonical SharedPreferences store for per-game hub progress across all playable modes.
 * Keeps hub badges, current level restore, and high scores unified without N ad-hoc prefs files.
 */
class HubProgressStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(modeId: String): ModeProgress = ModeProgress(
        currentLevel = prefs.getInt(key(modeId, "cur_lv"), 0).coerceAtLeast(0),
        bestLevel = prefs.getInt(key(modeId, "best_lv"), 0).coerceAtLeast(0),
        wins = prefs.getInt(key(modeId, "wins"), 0).coerceAtLeast(0),
        bestScore = prefs.getLong(key(modeId, "best_score"), 0L).coerceAtLeast(0L),
        totalStars = prefs.getInt(key(modeId, "stars"), 0).coerceAtLeast(0),
    )

    fun saveCurrentLevel(modeId: String, levelIndex: Int) {
        val current = load(modeId)
        val clamped = levelIndex.coerceAtLeast(0)
        prefs.edit()
            .putInt(key(modeId, "cur_lv"), clamped)
            .putInt(key(modeId, "best_lv"), maxOf(current.bestLevel, clamped))
            .apply()
    }

    fun recordWin(modeId: String, completedLevelIndex: Int, starsEarned: Int = 0) {
        val current = load(modeId)
        val nextBest = maxOf(current.bestLevel, completedLevelIndex + 1)
        prefs.edit()
            .putInt(key(modeId, "best_lv"), nextBest)
            .putInt(key(modeId, "wins"), current.wins + 1)
            .putInt(key(modeId, "stars"), current.totalStars + starsEarned.coerceAtLeast(0))
            .apply()
    }

    fun recordBestScore(modeId: String, score: Long): Long {
        val current = load(modeId)
        val best = maxOf(current.bestScore, score.coerceAtLeast(0L))
        if (best > current.bestScore) {
            prefs.edit().putLong(key(modeId, "best_score"), best).apply()
        }
        return best
    }

    private fun key(modeId: String, field: String): String = "${modeId}_$field"

    companion object {
        private const val PREFS_NAME = "hub_progress_v1"
    }
}
