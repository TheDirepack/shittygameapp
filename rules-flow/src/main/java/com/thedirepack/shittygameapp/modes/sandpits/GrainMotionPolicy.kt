package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GridPosition

/** Where a grain wants to go for one logical step. */
sealed interface GrainDestination {
    /** The grain cannot move this step. */
    data object Stay : GrainDestination

    /** The grain moves to an in-bounds, empty cell. */
    data class Move(val target: GridPosition) : GrainDestination

    /** The grain leaves the field through the open bottom boundary at [exitColumn]. */
    data class Exit(val exitColumn: Int) : GrainDestination
}

/**
 * Decides a grain's movement for one step given read-only occupancy information.
 *
 * Integration call site: the sand engine resolves one grain per decision through this policy,
 * which keeps the movement algorithm swappable without touching collection or outcome rules.
 * The default ([DOWNWARD]) implements the documented gravity rule; a future shared granular or
 * drop mechanic can be bound here once it can express the diagonal tie-break.
 */
fun interface GrainMotionPolicy {
    /**
     * @param position cell the grain occupies.
     * @param width field width in cells.
     * @param height field height in cells.
     * @param isFree read-only occupancy probe; true when the cell exists and holds no grain and no wall.
     */
    fun choose(position: GridPosition, width: Int, height: Int, isFree: (Int, Int) -> Boolean): GrainDestination

    companion object {
        /**
         * Documented lateral tie-break: prefer straight down; otherwise prefer down-left over
         * down-right. A grain in the bottom row exits the field straight down. Walls never yield;
         * grain-occupied cells are never enterable.
         */
        val DOWNWARD: GrainMotionPolicy = GrainMotionPolicy { position, width, height, isFree ->
            if (position.row == height - 1) {
                GrainDestination.Exit(position.column)
            } else if (isFree(position.row + 1, position.column)) {
                GrainDestination.Move(GridPosition(position.row + 1, position.column))
            } else if (position.column > 0 && isFree(position.row + 1, position.column - 1)) {
                GrainDestination.Move(GridPosition(position.row + 1, position.column - 1))
            } else if (position.column < width - 1 && isFree(position.row + 1, position.column + 1)) {
                GrainDestination.Move(GridPosition(position.row + 1, position.column + 1))
            } else {
                GrainDestination.Stay
            }
        }
    }
}
