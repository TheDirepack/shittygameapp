package com.thedirepack.shittygameapp.wfc

import kotlin.random.Random

/**
 * Collapse-order selection. The next cell is the uncollapsed cell with the fewest
 * possibilities (lowest entropy); ties go to the lowest row-major index so the
 * order is stable and deterministic. The tile to try is drawn from the cell's
 * possibilities with probability proportional to tile weight, using the caller's
 * seeded [Random]; candidates are visited in that weighted order, with the stable
 * tile-list order breaking sampling ties.
 */
internal class WfcSelector(private val tiles: List<WfcTile>) {

    /** Returns the row-major index of the lowest-entropy uncollapsed cell, or -1 when none exists. */
    fun selectCell(wave: WfcWave): Int {
        var selected = -1
        var bestCount = Int.MAX_VALUE
        for (cell in 0 until wave.cellCount) {
            val count = wave.count(cell)
            if (count > 1 && count < bestCount) {
                bestCount = count
                selected = cell
            }
        }
        return selected
    }

    /**
     * Orders [candidates] (tile indices) by weighted sampling without replacement.
     * Higher weight is more likely to come first; equal-weight tiles keep their
     * stable tile-list order relative to each other.
     */
    fun orderedCandidates(candidates: Set<Int>, rng: Random): List<Int> {
        val remaining = candidates.sorted().toMutableList()
        val ordered = ArrayList<Int>(remaining.size)
        while (remaining.isNotEmpty()) {
            val totalWeight = remaining.sumOf { tiles[it].weight }
            var draw = rng.nextDouble() * totalWeight
            var picked = remaining.size - 1
            for (i in remaining.indices) {
                draw -= tiles[remaining[i]].weight
                if (draw <= 0.0) {
                    picked = i
                    break
                }
            }
            ordered.add(remaining.removeAt(picked))
        }
        return ordered
    }
}
