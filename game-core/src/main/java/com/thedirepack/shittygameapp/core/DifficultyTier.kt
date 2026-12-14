package com.thedirepack.shittygameapp.core

/** Programmatic difficulty band assigned to a generated [GameLevel]. */
enum class DifficultyTier(val label: String) {
    TUTORIAL("Tutorial"),
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard"),
    EXPERT("Expert"),
    ;

    companion object {
        /** Maps a normalized difficulty score in `0.0..1.0` to a [DifficultyTier]. */
        fun fromScore(score: Double): DifficultyTier {
            val clamped = score.coerceIn(0.0, 1.0)
            return when {
                clamped < 0.18 -> TUTORIAL
                clamped < 0.38 -> EASY
                clamped < 0.62 -> MEDIUM
                clamped < 0.82 -> HARD
                else -> EXPERT
            }
        }
    }
}
