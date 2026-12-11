package com.thedirepack.shittygameapp.media

/**
 * Deterministic SplitMix64 generator. Identical seeds always produce identical
 * sequences on every platform; no global or platform random state is touched.
 */
internal class SeededRng(seed: Long) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += GOLDEN_GAMMA
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L // 0x94D049BB133111EB
        return z xor (z ushr 31)
    }

    /** Non-negative value in `0 until bound`. Modulo-based, so always bounded work. */
    fun nextLong(bound: Long): Long {
        require(bound > 0) { "bound must be positive, was $bound" }
        return (nextLong() ushr 1) % bound
    }

    fun nextInt(bound: Int): Int = nextLong(bound.toLong()).toInt()

    private companion object {
        // 0x9E3779B97F4A7C15 in two's-complement signed form.
        private const val GOLDEN_GAMMA = -0x61c8864680b583ebL
    }
}
