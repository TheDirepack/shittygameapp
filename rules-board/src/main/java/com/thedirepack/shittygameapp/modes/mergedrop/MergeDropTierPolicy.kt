package com.thedirepack.shittygameapp.modes.mergedrop

/**
 * merge_drop tile-tier policy. Tile values are powers of two; two equal tiles merge
 * into the next tier unless they already sit at the maximum tier. Maximum-tier tiles
 * therefore never merge: they behave like non-matching neighbours, which is what
 * lets the endless game reach a board where no move or merge is legal.
 *
 * This is the game's compatibility policy for the shared merge mechanic; the
 * mechanic itself owns commit safety and knows nothing about tiers.
 */
class MergeDropTierPolicy {
    val maxTileValue: Int get() = MAX_TILE_VALUE

    /** Equal values below the maximum tier merge. */
    fun canMerge(first: Int, second: Int): Boolean =
        first == second && first in MIN_MERGEABLE_VALUE until MAX_TILE_VALUE

    fun mergedValue(value: Int): Int {
        require(canMerge(value, value)) { "tiles of value $value must not merge" }
        return value * 2
    }

    companion object {
        const val MAX_TILE_VALUE = 2048
        const val MIN_MERGEABLE_VALUE = 2
    }
}
