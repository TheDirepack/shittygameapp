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
}
