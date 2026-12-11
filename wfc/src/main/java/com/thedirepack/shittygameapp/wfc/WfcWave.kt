package com.thedirepack.shittygameapp.wfc

/**
 * Mutable per-cell possibility sets for one collapse run. Cells are indexed in
 * row-major order. Supports snapshot/restore so the search can backtrack.
 */
internal class WfcWave(
    val width: Int,
    val height: Int,
    val tileCount: Int,
) {
    val cellCount: Int = width * height

    private var possibilities: Array<MutableSet<Int>> =
        Array(cellCount) { (0 until tileCount).toMutableSet() }

    fun possibilities(cell: Int): Set<Int> = possibilities[cell].toSet()

    fun count(cell: Int): Int = possibilities[cell].size

    fun collapsedTile(cell: Int): Int {
        val cellPossibilities = possibilities[cell]
        require(cellPossibilities.size == 1) { "cell $cell is not collapsed" }
        return cellPossibilities.single()
    }

    fun allCollapsed(): Boolean = possibilities.all { it.size == 1 }

    /** Collapses [cell] to exactly [tile]. Returns false when the tile is not possible. */
    fun collapseTo(cell: Int, tile: Int): Boolean {
        if (tile !in possibilities[cell]) return false
        if (possibilities[cell].size == 1) return true
        possibilities[cell] = mutableSetOf(tile)
        return true
    }

    /**
     * Restricts [cell] to [allowed]. Returns the number of removed possibilities,
     * or -1 when the cell became empty (a contradiction).
     */
    fun restrict(cell: Int, allowed: Set<Int>): Int {
        val current = possibilities[cell]
        val restricted = HashSet<Int>(current.size)
        for (tile in current) {
            if (tile in allowed) restricted.add(tile)
        }
        if (restricted.size == current.size) return 0
        possibilities[cell] = restricted
        return if (restricted.isEmpty()) -1 else current.size - restricted.size
    }

    /** Deep copy of the current possibilities, used as a backtracking checkpoint. */
    fun snapshot(): Array<MutableSet<Int>> =
        Array(possibilities.size) { possibilities[it].toMutableSet() }

    fun restore(snapshot: Array<MutableSet<Int>>) {
        possibilities = Array(snapshot.size) { snapshot[it].toMutableSet() }
    }
}
