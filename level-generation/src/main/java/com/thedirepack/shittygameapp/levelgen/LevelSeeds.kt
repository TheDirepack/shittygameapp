package com.thedirepack.shittygameapp.levelgen

/**
 * Stable, distinct seed derivation for unbounded level progressions.
 *
 * For a fixed [baseSeed], [forLevel] is injective in [levelIndex]: the golden-ratio
 * step is odd, so `(levelIndex + 1) * GOLDEN_RATIO` never collides modulo 2^64, XOR
 * with the base seed preserves distinctness, and the splitmix64 finalizer is a
 * bijection. The same call therefore always returns the same seed on every JVM.
 */
object LevelSeeds {
    fun forLevel(baseSeed: Long, levelIndex: Int): Long {
        require(levelIndex >= 0) { "levelIndex must be non-negative, was $levelIndex" }
        val step = (levelIndex.toULong() + 1UL) * GOLDEN_RATIO
        return mix64(baseSeed.toULong() xor step).toLong()
    }

    private val GOLDEN_RATIO: ULong = 0x9E3779B97F4A7C15UL

    /** Bijective splitmix64 finalizer. */
    private fun mix64(value: ULong): ULong {
        var z = value
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9UL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBUL
        return z xor (z shr 31)
    }
}
