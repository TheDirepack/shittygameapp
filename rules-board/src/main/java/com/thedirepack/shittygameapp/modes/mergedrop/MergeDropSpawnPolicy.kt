package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import com.thedirepack.shittygameapp.mechanics.grid.GridOccupancyEngine

/**
 * merge_drop spawn policy. A spawn consumes exactly two draws from the state's rng
 * word: first the cell (uniform over the empty cells in row-major order), then the
 * value (2 with probability 0.9, 4 with probability 0.1, from ten equally likely
 * unsigned residues). Placement goes through the shared occupancy engine so bounds,
 * duplicates and footprints stay its invariant. Board obstacles are never spawn cells.
 */
object MergeDropSpawnPolicy {
    /** All unoccupied, obstacle-free positions in stable row-major order. */
    fun emptyPositions(board: GridBoard<Int>): List<GridPosition> {
        val occupied = HashSet<GridPosition>()
        for (item in board.items) occupied.addAll(item.cells)
        val positions = ArrayList<GridPosition>(board.width * board.height - occupied.size)
        for (row in 0 until board.height) {
            for (column in 0 until board.width) {
                val position = GridPosition(row, column)
                if (position !in occupied && position !in board.obstacles) positions += position
            }
        }
        return positions
    }

    /** Result of one spawn; [item] is the placed tile with its fresh id. */
    data class SpawnedTile(
        val board: GridBoard<Int>,
        val item: GridItem<Int>,
        val rng: Long,
        val nextItemId: Long,
    )

    /**
     * Spawns one tile into an empty cell, or returns null when the board is full.
     * [nextItemId] names the new tile; the result carries the advanced rng and the
     * incremented counter.
     */
    fun spawn(board: GridBoard<Int>, rng: Long, nextItemId: Long): SpawnedTile? {
        val empties = emptyPositions(board)
        if (empties.isEmpty()) return null
        var state = rng
        val (afterCellDraw, cellDraw) = MergeDropRandom.next(state)
        state = afterCellDraw
        val position = empties[Math.floorMod(cellDraw, empties.size)]
        val (afterValueDraw, valueDraw) = MergeDropRandom.next(state)
        state = afterValueDraw
        val value = if (java.lang.Long.remainderUnsigned(valueDraw, SPAWN_VALUE_BUCKETS) == 0L) 4 else 2
        val item = GridItem(MergeDropState.tileId(nextItemId), setOf(position), value)
        val placed = GridOccupancyEngine(board).place(item, setOf(position))
        check(placed.accepted) { "spawning into an empty cell must be accepted: ${placed.rejectionCode}" }
        return SpawnedTile(placed.board, item, state, nextItemId + 1)
    }

    private const val SPAWN_VALUE_BUCKETS = 10L
}
