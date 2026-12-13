package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GridPosition

/**
 * Standard 7 tetrominoes (I, O, T, S, Z, J, L) with deterministic 90-degree clockwise rotation.
 *
 * Rotation is applied in screen coordinates (row grows downward), mapping `(x, y)` to
 * `(-y, x)` and re-normalizing the bounding box to the origin, so four successive rotations
 * return to the base orientation.
 */
object SandBlocksPieces {
    /** Base orientations as `(col, row)` offsets. Order: I, O, T, S, Z, J, L. */
    val baseShapes: List<List<Pair<Int, Int>>> = listOf(
        listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1), // I
        listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), // O
        listOf(0 to 0, 1 to 0, 2 to 0, 1 to 1), // T
        listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1), // S
        listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1), // Z
        listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1), // J
        listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1), // L
    )

    const val SHAPE_COUNT = 7

    fun rotatedCells(shapeIndex: Int, rotation: Int): List<GridPosition> {
        require(shapeIndex in baseShapes.indices) { "shapeIndex out of range: $shapeIndex" }
        var cells = baseShapes[shapeIndex]
        repeat(((rotation % 4) + 4) % 4) {
            cells = cells.map { (x, y) -> -y to x }
            val minX = cells.minOf { it.first }
            val minY = cells.minOf { it.second }
            cells = cells.map { (x, y) -> (x - minX) to (y - minY) }
        }
        return cells.map { (x, y) -> GridPosition(row = y, column = x) }
    }
}

/**
 * A falling polyomino rendered onto the fine-grained sand grid.
 * [gridX]/[gridY] are grain coordinates of the rotated bounding box's top-left corner.
 */
data class ActiveSandPiece(
    val shapeIndex: Int,
    val rotation: Int,
    val color: ColorId,
    val gridX: Int,
    val gridY: Int,
) {
    /** Expands every tetromino cell into a [grainScale] x [grainScale] block of grain cells. */
    fun occupiedGrainCells(grainScale: Int): List<GridPosition> {
        require(grainScale > 0) { "grainScale must be positive" }
        val cells = SandBlocksPieces.rotatedCells(shapeIndex, rotation)
        val occupied = ArrayList<GridPosition>(cells.size * grainScale * grainScale)
        for (cell in cells) {
            val baseRow = gridY + cell.row * grainScale
            val baseCol = gridX + cell.column * grainScale
            for (dy in 0 until grainScale) {
                for (dx in 0 until grainScale) {
                    occupied.add(GridPosition(baseRow + dy, baseCol + dx))
                }
            }
        }
        return occupied
    }
}
