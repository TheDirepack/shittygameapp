package com.thedirepack.shittygameapp.core

/**
 * Exposure rule for target pixels: a pixel is exposed when any of its four cardinal
 * neighbors is empty space (a removed/null cell) or lies outside the grid. Diagonal
 * adjacency does not expose a pixel. Exposure is a property of the position alone;
 * it does not depend on any job's color.
 */
internal object TargetExposure {
    private val dx = intArrayOf(-1, 1, 0, 0)
    private val dy = intArrayOf(0, 0, -1, 1)

    fun isExposed(grid: PixelGrid, row: Int, column: Int): Boolean {
        for (i in 0 until 4) {
            val r = row + dy[i]
            val c = column + dx[i]
            if (r !in 0 until grid.height || c !in 0 until grid.width) return true
            if (grid.pixels[r * grid.width + c] == null) return true
        }
        return false
    }

    /** First exposed pixel of [color] in row-major order, or null when none exists. */
    fun firstExposed(grid: PixelGrid, color: ColorId): GridPosition? {
        for (row in 0 until grid.height) {
            for (column in 0 until grid.width) {
                if (grid.pixels[row * grid.width + column] != color) continue
                if (isExposed(grid, row, column)) return GridPosition(row, column)
            }
        }
        return null
    }

    /**
     * Perimeter reachability: empty cells are reachable when the space outside the
     * grid floods into them through four-connected empty space from the boundary; a
     * non-null pixel is reachable when it lies on the outer boundary (ants can always
     * walk around the outside of the nest) or has a four-neighbor in that reachable
     * empty set. Interior pockets sealed behind intact pixels are never reachable.
     * Empty cells report their own membership in the flooded set.
     */
    fun isPerimeterReachable(grid: PixelGrid, row: Int, column: Int): Boolean {
        val index = row * grid.width + column
        if (grid.pixels[index] == null) return perimeterReachableEmpties(grid)[index]
        if (row == 0 || row == grid.height - 1 || column == 0 || column == grid.width - 1) return true
        val reachable = perimeterReachableEmpties(grid)
        for (i in 0 until 4) {
            val r = row + dy[i]
            val c = column + dx[i]
            if (r !in 0 until grid.height || c !in 0 until grid.width) continue
            if (reachable[r * grid.width + c]) return true
        }
        return false
    }

    /**
     * First perimeter-reachable pixel of [color], scanned bottom-up (and left-to-right
     * within a row), so ants marching up from the nest at the bottom eat from the
     * bottom / outer edge inward instead of blinking blocks off the top.
     */
    fun firstPerimeterReachableBottomUp(grid: PixelGrid, color: ColorId): GridPosition? {
        val reachable = perimeterReachableEmpties(grid)
        for (row in grid.height - 1 downTo 0) {
            for (column in 0 until grid.width) {
                if (grid.pixels[row * grid.width + column] != color) continue
                if (row == 0 || row == grid.height - 1 || column == 0 || column == grid.width - 1) {
                    return GridPosition(row, column)
                }
                for (i in 0 until 4) {
                    val r = row + dy[i]
                    val c = column + dx[i]
                    if (r !in 0 until grid.height || c !in 0 until grid.width) continue
                    if (reachable[r * grid.width + c]) return GridPosition(row, column)
                }
            }
        }
        return null
    }

    /**
     * Perimeter-reachable pixel of [color] nearest to ([originRow], [originCol]) in
     * Euclidean distance (tie-broken bottom-up, then left-to-right), so each active slot's
     * ants target the closest reachable block to that slot's node in the UI.
     */
    fun nearestPerimeterReachable(
        grid: PixelGrid,
        color: ColorId,
        originRow: Double,
        originCol: Double,
    ): GridPosition? {
        val reachable = perimeterReachableEmpties(grid)
        var bestPos: GridPosition? = null
        var bestDistSq = Double.POSITIVE_INFINITY
        for (row in grid.height - 1 downTo 0) {
            for (column in 0 until grid.width) {
                if (grid.pixels[row * grid.width + column] != color) continue
                val isReachable = if (row == 0 || row == grid.height - 1 || column == 0 || column == grid.width - 1) {
                    true
                } else {
                    var adj = false
                    for (i in 0 until 4) {
                        val r = row + dy[i]
                        val c = column + dx[i]
                        if (r in 0 until grid.height && c in 0 until grid.width && reachable[r * grid.width + c]) {
                            adj = true
                            break
                        }
                    }
                    adj
                }
                if (!isReachable) continue
                val dr = row - originRow
                val dc = column - originCol
                val distSq = dr * dr + dc * dc
                if (distSq < bestDistSq) {
                    bestDistSq = distSq
                    bestPos = GridPosition(row, column)
                }
            }
        }
        return bestPos
    }

    /**
     * Membership of every cell in the empty set reachable by a four-neighbor flood
     * that starts at all boundary empty cells (the out-of-bounds perimeter edges).
     */
    private fun perimeterReachableEmpties(grid: PixelGrid): BooleanArray {
        val width = grid.width
        val height = grid.height
        val reachable = BooleanArray(width * height)
        val queue = ArrayDeque<Int>()
        fun flood(row: Int, column: Int) {
            val index = row * width + column
            if (grid.pixels[index] != null || reachable[index]) return
            reachable[index] = true
            queue.addLast(index)
        }
        for (row in 0 until height) {
            flood(row, 0)
            flood(row, width - 1)
        }
        for (column in 0 until width) {
            flood(0, column)
            flood(height - 1, column)
        }
        while (queue.isNotEmpty()) {
            val index = queue.removeFirst()
            val r = index / width
            val c = index % width
            for (i in 0 until 4) {
                val nr = r + dy[i]
                val nc = c + dx[i]
                if (nr !in 0 until height || nc !in 0 until width) continue
                val neighbor = nr * width + nc
                if (grid.pixels[neighbor] != null || reachable[neighbor]) continue
                reachable[neighbor] = true
                queue.addLast(neighbor)
            }
        }
        return reachable
    }
}
