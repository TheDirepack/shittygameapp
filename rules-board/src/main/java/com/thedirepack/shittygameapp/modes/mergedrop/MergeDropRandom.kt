package com.thedirepack.shittygameapp.modes.mergedrop

/**
 * Deterministic spawn randomness for merge_drop: SplitMix64 expressed as a pure
 * transition on the [MergeDropState.rng] word. No platform-global random and no
 * mutable state, so a restored state replays its spawn stream exactly.
 */
object MergeDropRandom {
    /** Returns the next stream state and 64 fresh bits. */
    fun next(state: Long): Pair<Long, Long> {
        val advanced = state + GAMMA
        var z = advanced
        z = (z xor (z ushr 30)) * MIX1
        z = (z xor (z ushr 27)) * MIX2
        z = z xor (z ushr 31)
        return advanced to z
    }

    private const val GAMMA = -7046029254386353131L
    private const val MIX1 = -4658895280553007687L
    private const val MIX2 = -7723592293110705685L
}
