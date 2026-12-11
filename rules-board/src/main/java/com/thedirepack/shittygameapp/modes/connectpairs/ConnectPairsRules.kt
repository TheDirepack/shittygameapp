package com.thedirepack.shittygameapp.modes.connectpairs

import kotlin.math.abs

/** Pure geometry, path and win predicates shared by the controller, generator and tests. */
object ConnectPairsRules {

    fun inBounds(width: Int, height: Int, cell: Int): Boolean = cell in 0 until width * height

    fun rowOf(width: Int, cell: Int): Int = cell / width

    fun colOf(width: Int, cell: Int): Int = cell % width

    fun cellIndex(width: Int, row: Int, col: Int): Int = row * width + col

    /** True when [a] and [b] are distinct in-bounds cells sharing an edge (no diagonals). */
    fun areOrthogonallyAdjacent(width: Int, height: Int, a: Int, b: Int): Boolean {
        if (a == b) return false
        if (!inBounds(width, height, a) || !inBounds(width, height, b)) return false
        val rowDelta = abs(rowOf(width, a) - rowOf(width, b))
        val colDelta = abs(colOf(width, a) - colOf(width, b))
        return rowDelta + colDelta == 1
    }

    /** Orthogonal in-bounds neighbors of [cell] in stable order: up, down, left, right. */
    fun neighbors(width: Int, height: Int, cell: Int): List<Int> {
        val row = rowOf(width, cell)
        val col = colOf(width, cell)
        val result = mutableListOf<Int>()
        if (row > 0) result += cell - width
        if (row < height - 1) result += cell + width
        if (col > 0) result += cell - 1
        if (col < width - 1) result += cell + 1
        return result
    }

    /** The endpoint of [pairEndpoints] that is not [start]; [pairEndpoints] holds exactly two. */
    fun otherEndpoint(pairEndpoints: List<Int>, start: Int): Int = pairEndpoints.first { it != start }

    /** A path is complete when it ends on the pair endpoint it did not start from. */
    fun isPathComplete(pairEndpoints: List<Int>, path: List<Int>): Boolean {
        if (path.size < 2) return false
        return path.last() == otherEndpoint(pairEndpoints, path.first())
    }

    /**
     * Win when every pair has a complete path and every required cell is covered by some
     * path. Endpoints of connected pairs are always covered by their own paths, so the
     * required set is what the drawn paths must additionally cover. Pair connectivity is
     * required even when [requiredCells] is already fully covered, and coverage alone is
     * never a win.
     */
    fun isWon(
        pairEndpoints: Map<Int, List<Int>>,
        paths: Map<Int, List<Int>>,
        requiredCells: Set<Int>,
        pathCells: Set<Int>,
    ): Boolean {
        if (pairEndpoints.isEmpty()) return false
        if (requiredCells.any { it !in pathCells }) return false
        for ((pairId, endpoints) in pairEndpoints) {
            val path = paths[pairId] ?: return false
            if (!isPathComplete(endpoints, path)) return false
        }
        return true
    }
}
