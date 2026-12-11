package com.thedirepack.shittygameapp.modes.scenefix

/**
 * SplitMix64: small, fully deterministic PRNG. Independent of platform-global randomness;
 * identical seeds produce identical streams on every platform.
 */
internal class SceneFixRandom(seed: Long) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += GAMMA
        var z = state
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        return z xor (z ushr 31)
    }

    /** Uniform value in [0, bound). */
    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive, was $bound" }
        return (nextLong() ushr 33).mod(bound.toLong()).toInt()
    }

    /** Uniform value in [-spread, spread]. */
    fun nextJitter(spread: Int): Int {
        require(spread >= 0) { "spread must be >= 0, was $spread" }
        return nextInt(2 * spread + 1) - spread
    }

    companion object {
        private const val GAMMA = -7046029254386353131L // 0x9E3779B97F4A7C15
        private const val MIX_1 = -4658895280553007687L // 0xBF58476D1CE4E5B9
        private const val MIX_2 = -7723592293110705685L // 0x94D049BB133111EB

        /** Mixes a seed with a level index so (seed, levelIndex) pairs decorrelate. */
        fun mix(seed: Long, levelIndex: Int): Long =
            SceneFixRandom(seed xor (levelIndex.toLong() * GAMMA)).nextLong()
    }
}
