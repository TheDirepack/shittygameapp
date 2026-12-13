package com.thedirepack.shittygameapp.core

/**
 * Canonical falling-sand physics shared by every granular mode.
 *
 * Grains are plain non-null pixels in a [PixelGrid]. A grain is moved atomically: it is
 * removed from its cell and written into an empty, non-wall cell, so the per-color grain
 * count is strictly conserved by [stepOnce] and [settle].
 *
 * Scan order is bottom-up (`row = height - 2 downTo 0`) so a grain can move at most once per
 * step. Column scan direction and the primary diagonal both alternate with `stepIndex % 2`,
 * which keeps piles symmetric without any bias over an even number of steps.
 */
class GranularSandPhysics(override val id: String = "granular-sand") : GridPhysics {

    data class SandStepResult(val grid: PixelGrid, val movedCount: Int)

    /** Runs [stepOnce] until no grain moves, bounded by `grid.height * grid.width` steps. */
    override fun settle(grid: PixelGrid): PixelGrid {
        var current = grid
        val maxSteps = grid.height * grid.width
        var step = 0
        while (step < maxSteps) {
            val result = stepOnce(current, stepIndex = step)
            if (result.movedCount == 0) return result.grid
            current = result.grid
            step += 1
        }
        return current
    }

    /**
     * Advances every grain by at most one cell.
     *
     * @param stepIndex alternates scan direction and the diagonal tie-break between steps.
     * @param walls optional flat-indexed (`row * width + col`) mask; `true` marks an immovable
     *   cell that no grain may enter. Walls do not hold grains; they only block entry.
     */
    fun stepOnce(grid: PixelGrid, stepIndex: Int = 0, walls: BooleanArray? = null): SandStepResult {
        val width = grid.width
        val height = grid.height
        val pixels = grid.pixels.toMutableList()
        val leftToRight = stepIndex % 2 == 0
        var moved = 0

        fun wallAt(index: Int): Boolean = walls != null && index < walls.size && walls[index]

        for (row in height - 2 downTo 0) {
            val columns = if (leftToRight) (0 until width) else (width - 1 downTo 0)
            for (col in columns) {
                val index = row * width + col
                val color = pixels[index] ?: continue

                // Straight down.
                val below = index + width
                if (pixels[below] == null && !wallAt(below)) {
                    pixels[below] = color
                    pixels[index] = null
                    moved += 1
                    continue
                }

                // Diagonals: primary alternates with parity so piles grow symmetrically.
                val diagonalOrder = if (leftToRight) intArrayOf(-1, 1) else intArrayOf(1, -1)
                for (delta in diagonalOrder) {
                    val targetCol = col + delta
                    if (targetCol < 0 || targetCol >= width) continue
                    val diagonal = (row + 1) * width + targetCol
                    if (pixels[diagonal] == null && !wallAt(diagonal)) {
                        pixels[diagonal] = color
                        pixels[index] = null
                        moved += 1
                        break
                    }
                }
            }
        }

        return SandStepResult(if (moved == 0) grid else PixelGrid(width, height, pixels), moved)
    }

    /**
     * Returns the flat indices (`row * width + col`) of every 4-connected same-color sand
     * region that touches both column 0 and column `width - 1`.
     */
    fun findLeftToRightColorSpans(grid: PixelGrid): Set<Int> {
        val width = grid.width
        val pixels = grid.pixels
        val visited = BooleanArray(pixels.size)
        val spans = HashSet<Int>()

        for (start in pixels.indices) {
            if (visited[start]) continue
            val color = pixels[start]
            if (color == null) {
                visited[start] = true
                continue
            }
            // Iterative flood fill of this same-color region.
            val region = ArrayList<Int>()
            val stack = ArrayDeque<Int>()
            stack.add(start)
            visited[start] = true
            var touchesLeft = false
            var touchesRight = false
            while (stack.isNotEmpty()) {
                val current = stack.removeLast()
                region.add(current)
                val col = current % width
                if (col == 0) touchesLeft = true
                if (col == width - 1) touchesRight = true
                val neighbors = intArrayOf(
                    current - width,
                    current + width,
                    if (col > 0) current - 1 else -1,
                    if (col < width - 1) current + 1 else -1,
                )
                for (neighbor in neighbors) {
                    if (neighbor < 0 || neighbor >= pixels.size) continue
                    if (visited[neighbor]) continue
                    if (pixels[neighbor] != color) continue
                    visited[neighbor] = true
                    stack.add(neighbor)
                }
            }
            if (touchesLeft && touchesRight) spans.addAll(region)
        }
        return spans
    }

    /** Returns a grid with the given flat indices emptied. */
    fun clearIndices(grid: PixelGrid, indices: Set<Int>): PixelGrid {
        if (indices.isEmpty()) return grid
        val pixels = grid.pixels.toMutableList()
        for (index in indices) {
            if (index in pixels.indices) pixels[index] = null
        }
        return PixelGrid(grid.width, grid.height, pixels)
    }
}
