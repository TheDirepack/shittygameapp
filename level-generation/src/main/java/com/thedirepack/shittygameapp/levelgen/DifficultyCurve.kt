package com.thedirepack.shittygameapp.levelgen

import kotlin.math.exp

/** Maps a zero-based [levelIndex] to a target normalized difficulty score in `0.0..1.0`. */
fun interface DifficultyCurve {
    fun targetDifficulty(levelIndex: Int): Double
}

/**
 * Commercial puzzle-style sawtooth progression curve:
 * starts gently (`~0.14` at level 0), ramps asymptotically toward `0.94`, and inserts a
 * subtle `-0.08` breather dip every 5th level (`levelIndex % 5 == 0`, `levelIndex > 0`).
 */
class SawtoothDifficultyCurve(
    private val floor: Double = 0.14,
    private val ceiling: Double = 0.94,
    private val rampRate: Double = 0.085,
    private val breatherPeriod: Int = 5,
    private val breatherDip: Double = 0.08,
) : DifficultyCurve {
    override fun targetDifficulty(levelIndex: Int): Double {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val base = floor + (ceiling - floor) * (1.0 - exp(-rampRate * levelIndex))
        val dip = if (levelIndex > 0 && breatherPeriod > 0 && levelIndex % breatherPeriod == 0) {
            breatherDip
        } else {
            0.0
        }
        return (base - dip).coerceIn(0.0, 1.0)
    }
}

/** Strictly non-decreasing logarithmic difficulty curve for linear progression modes. */
class MonotonicDifficultyCurve(
    private val floor: Double = 0.12,
    private val ceiling: Double = 0.95,
    private val rampRate: Double = 0.09,
) : DifficultyCurve {
    override fun targetDifficulty(levelIndex: Int): Double {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        return (floor + (ceiling - floor) * (1.0 - exp(-rampRate * levelIndex))).coerceIn(0.0, 1.0)
    }
}
