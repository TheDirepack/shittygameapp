package com.thedirepack.shittygameapp.modes.connectpairs

/**
 * Domain intents for connect_pairs. Cells are row-major board indices, not screen
 * coordinates; pair ids run `0 until ConnectPairsState.pairCount`.
 */
sealed interface ConnectPairsAction {
    /**
     * Draw the path of [pairId] one cell further.
     *
     * When the pair has no path yet, [cell] must be one of the pair's endpoints and the
     * path starts there. When the pair has an in-progress path, [cell] must be
     * orthogonally adjacent to the current head; stepping onto the matching endpoint
     * completes the pair. Drawing never shares cells, crosses another color, or enters
     * blocked cells: paths are cell-exclusive, so a crossing would require sharing a cell.
     */
    data class Draw(val pairId: Int, val cell: Int) : ConnectPairsAction

    /** Remove the head cell of the currently active in-progress path. */
    data object Retrace : ConnectPairsAction

    /** Remove the entire path of [pairId], whether in progress or complete. */
    data class Erase(val pairId: Int) : ConnectPairsAction
}
