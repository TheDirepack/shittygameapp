package com.thedirepack.shittygameapp.modes.roperelease

/**
 * Deterministic xorshift64* pseudo-random source for `rope_release` generation.
 * It never reads platform-global randomness; identical seeds reproduce identical
 * streams on every platform and run. Rejection loops in bounded draws are bounded
 * (the java.util.Random scheme) so generation cannot loop indefinitely.
 */
class RopeDeterministicRandom(seed: Long) {

    private var state: Long = mix64(seed + SEED_GOLDEN)

    /** Raw uniform 64-bit value. */
    fun nextLong(): Long {
        var x = state
        x = x xor (x ushr 12)
        x = x xor (x ushr 25)
        x = x xor (x ushr 27)
        state = x
        return x * MIX_STAR
    }

    /** Uniform double in [0, 1). */
    fun nextDouble(): Double = (nextLong() ushr 11) * DOUBLE_UNIT

    /** Uniform long in [0, bound); requires [bound] > 0. */
    fun nextLong(bound: Long): Long {
        require(bound > 0L) { "bound must be positive" }
        if (bound and (bound - 1L) == 0L) return nextLong() and (bound - 1L)
        var candidate = nextLong() ushr 1
        while (candidate - (candidate % bound) + (bound - 1L) < 0L) {
            candidate = nextLong() ushr 1
        }
        return candidate % bound
    }

    /** Uniform int in [0, bound); requires [bound] > 0. */
    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        return nextLong(bound.toLong()).toInt()
    }

    /** Uniform boolean. */
    fun nextBoolean(): Boolean = (nextLong() and 1L) == 1L

    companion object {
        private val SEED_GOLDEN = 0x9e3779b97f4a7c15UL.toLong()
        private val MIX_STAR = 0x2545f4914f6cdd1dUL.toLong()
        private val DOUBLE_UNIT = 1.0 / (1L shl 53)

        /** SplitMix64 finalizer used for seed derivation. */
        fun mix64(value: Long): Long {
            var z = value + SEED_GOLDEN
            z = (z xor (z ushr 30)) * 0xbf58476d1ce4e5b9UL.toLong()
            z = (z xor (z ushr 27)) * 0x94d049bb133111ebUL.toLong()
            return z xor (z ushr 31)
        }

        /**
         * Stable per-stream seed for the tuple (id, version, seed, levelIndex, stream).
         * Independent streams let retries vary without disturbing earlier attempts.
         */
        fun deriveSeed(
            id: String,
            version: Int,
            seed: Long,
            levelIndex: Int,
            stream: Long = 0L,
        ): Long {
            var h = mix64(seed)
            h = mix64(h xor mix64(levelIndex.toLong()))
            h = mix64(h xor mix64(version.toLong()))
            for (element in id) h = mix64(h xor element.code.toLong())
            h = mix64(h xor mix64(stream))
            return h
        }
    }
}
