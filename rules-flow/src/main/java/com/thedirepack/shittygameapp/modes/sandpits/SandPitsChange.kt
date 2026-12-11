package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GridPosition

/** Stable change records emitted by a settled step. */
sealed interface SandPitsChange {
    /** A grain moved exactly one cell to [to] from [from]. */
    data class GrainMoved(val color: Int, val from: GridPosition, val to: GridPosition) : SandPitsChange

    /** A grain of [color] left the field at [exitColumn] and was collected by [receiverId]. */
    data class GrainReceived(val receiverId: String, val color: Int, val exitColumn: Int) : SandPitsChange

    /**
     * A grain of [color] left the field at [exitColumn] without being collected
     * (no mouth there, wrong color, or the matching receiver was already full).
     * Declared losses are accounted for in conservation; they never vanish silently.
     */
    data class GrainLost(val color: Int, val exitColumn: Int) : SandPitsChange
}
