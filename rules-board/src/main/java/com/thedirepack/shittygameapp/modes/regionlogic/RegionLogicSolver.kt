package com.thedirepack.shittygameapp.modes.regionlogic

/**
 * Bounded backtracking solver over the shared constraint helpers. Used by the generator
 * to keep only uniquely solvable puzzles, and by tests to count solutions.
 */
object RegionLogicSolver {

    /**
     * Counts solutions for [cells] (0 = empty), stopping early once [limit] is reached.
     * Returns a value in 0..[limit].
     */
    fun countSolutions(cells: List<Int>, limit: Int = 2): Int {
        require(cells.size == REGION_LOGIC_CELLS)
        require(limit >= 1)
        if (RegionLogicConstraints.conflicts(cells).isNotEmpty()) return 0
        val work = cells.toMutableList()
        return countFrom(work, firstEmpty(work), limit)
    }

    /** Returns one solved grid, or null when the puzzle has no solution. */
    fun solve(cells: List<Int>): List<Int>? {
        if (RegionLogicConstraints.conflicts(cells).isNotEmpty()) return null
        val work = cells.toMutableList()
        return if (solveFrom(work, firstEmpty(work))) work.toList() else null
    }

    private fun firstEmpty(cells: List<Int>): Int = cells.indexOf(0)

    private fun countFrom(cells: MutableList<Int>, index: Int, limit: Int): Int {
        if (index == -1) return 1
        var count = 0
        for (value in 1..REGION_LOGIC_SIZE) {
            if (!isPlacementLegal(cells, index, value)) continue
            cells[index] = value
            count += countFrom(cells, firstEmpty(cells), limit - count)
            cells[index] = 0
            if (count >= limit) return count
        }
        return count
    }

    private fun solveFrom(cells: MutableList<Int>, index: Int): Boolean {
        if (index == -1) return true
        for (value in 1..REGION_LOGIC_SIZE) {
            if (!isPlacementLegal(cells, index, value)) continue
            cells[index] = value
            if (solveFrom(cells, firstEmpty(cells))) return true
            cells[index] = 0
        }
        return false
    }

    private fun isPlacementLegal(cells: List<Int>, index: Int, value: Int): Boolean {
        for (peer in RegionLogicConstraints.peers(index)) {
            if (cells[peer] == value) return false
        }
        return true
    }
}
