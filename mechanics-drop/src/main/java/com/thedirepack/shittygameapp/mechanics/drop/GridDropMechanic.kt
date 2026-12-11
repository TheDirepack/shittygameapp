package com.thedirepack.shittygameapp.mechanics.drop

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard

/**
 * Canonical grid drop mechanic over [GridBoard].
 *
 * Moves every eligible body one cell per logical step in the requested
 * direction, in stable front-to-back order, checking the entire multi-cell
 * footprint before each individual body move. `settled` is true exactly when
 * no movable body can advance. Knows no game: direction and movability are
 * the only policies, both supplied by the caller. It never merges, scores,
 * spawns, or clears rows, and it preserves item ids, values, footprints, and
 * the total item count.
 */
class GridDropMechanic : DropMechanic {

    override fun <T> step(
        board: GridBoard<T>,
        direction: DropDirection,
        policy: DropPolicy<T>,
    ): DropResult<T> {
        val outcome = resolveStep(board, direction, policy)
        val settled = outcome.changes.isEmpty() || !canAnyBodyAdvance(outcome.board, direction, policy)
        return DropResult(outcome.board, outcome.changes, settled)
    }

    override fun <T> settle(
        board: GridBoard<T>,
        direction: DropDirection,
        policy: DropPolicy<T>,
        maxSteps: Int,
    ): DropResult<T> {
        require(maxSteps >= 0) { "maxSteps must be non-negative, was $maxSteps" }
        var current = board
        val accumulated = mutableListOf<DropChange>()
        var appliedSteps = 0
        while (appliedSteps < maxSteps) {
            val outcome = resolveStep(current, direction, policy)
            if (outcome.changes.isEmpty()) {
                return DropResult(current, accumulated, settled = true)
            }
            current = outcome.board
            accumulated += outcome.changes
            appliedSteps++
        }
        // Budget exhausted: settled only if no movable body can advance anymore.
        return DropResult(current, accumulated, settled = !canAnyBodyAdvance(current, direction, policy))
    }

    /**
     * One logical step: every movable body advances at most one cell, front
     * bodies first, each move committed atomically or skipped entirely.
     */
    private fun <T> resolveStep(
        board: GridBoard<T>,
        direction: DropDirection,
        policy: DropPolicy<T>,
    ): StepOutcome<T> {
        val order = DropResolutionOrder.movableInResolutionOrder(board, direction, policy)
        if (order.isEmpty()) return StepOutcome(board, emptyList())
        val occupancy = DropOccupancyIndex(board.items)
        val moves = HashMap<String, Set<GridPosition>>()
        val changes = mutableListOf<DropChange>()
        for (item in order) {
            val destination = DropFootprint.shift(item.cells, direction)
            if (!DropFootprint.isAcceptable(board, destination, item.id, occupancy)) continue
            occupancy.relocate(item.id, item.cells, destination)
            moves[item.id] = destination
            changes += DropChange(item.id, item.cells, destination)
        }
        if (changes.isEmpty()) return StepOutcome(board, emptyList())
        val nextItems = board.items.map { item ->
            val destination = moves[item.id]
            if (destination == null) item else item.copy(cells = destination)
        }
        return StepOutcome(board.copy(items = nextItems), changes)
    }

    /** True when some movable body could advance one cell from [board] right now. */
    private fun <T> canAnyBodyAdvance(
        board: GridBoard<T>,
        direction: DropDirection,
        policy: DropPolicy<T>,
    ): Boolean {
        val occupancy = DropOccupancyIndex(board.items)
        for (item in board.items) {
            if (!policy.isMovable(item)) continue
            val destination = DropFootprint.shift(item.cells, direction)
            if (DropFootprint.isAcceptable(board, destination, item.id, occupancy)) return true
        }
        return false
    }

    private data class StepOutcome<T>(
        val board: GridBoard<T>,
        val changes: List<DropChange>,
    )
}
