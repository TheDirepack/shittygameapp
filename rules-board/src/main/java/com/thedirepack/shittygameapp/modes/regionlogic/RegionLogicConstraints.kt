package com.thedirepack.shittygameapp.modes.regionlogic

/** Pure constraint helpers shared by the controller, the solver and the generator. */
object RegionLogicConstraints {

    /** All peer indices for [index]: same row, same column, same 2x2 box (excluding itself). */
    fun peers(index: Int): Set<Int> {
        val row = index / REGION_LOGIC_SIZE
        val col = index % REGION_LOGIC_SIZE
        val result = LinkedHashSet<Int>()
        for (c in 0 until REGION_LOGIC_SIZE) result += regionLogicIndex(row, c)
        for (r in 0 until REGION_LOGIC_SIZE) result += regionLogicIndex(r, col)
        val boxRow = (row / REGION_LOGIC_BOX) * REGION_LOGIC_BOX
        val boxCol = (col / REGION_LOGIC_BOX) * REGION_LOGIC_BOX
        for (r in boxRow until boxRow + REGION_LOGIC_BOX) {
            for (c in boxCol until boxCol + REGION_LOGIC_BOX) {
                result += regionLogicIndex(r, c)
            }
        }
        result -= index
        return result
    }

    /** Indices of every non-zero cell that shares a unit with another cell of the same value. */
    fun conflicts(cells: List<Int>): Set<Int> {
        require(cells.size == REGION_LOGIC_CELLS)
        val conflicts = LinkedHashSet<Int>()
        for (index in cells.indices) {
            val value = cells[index]
            if (value == 0) continue
            for (peer in peers(index)) {
                if (cells[peer] == value) {
                    conflicts += index
                    conflicts += peer
                }
            }
        }
        return conflicts
    }

    fun isComplete(cells: List<Int>): Boolean = cells.all { it != 0 }

    /** True when the grid is full and satisfies every row, column and box constraint. */
    fun isSolved(cells: List<Int>): Boolean =
        isComplete(cells) && conflicts(cells).isEmpty()

    fun isValidValue(value: Int): Boolean = value in 1..REGION_LOGIC_SIZE
}
