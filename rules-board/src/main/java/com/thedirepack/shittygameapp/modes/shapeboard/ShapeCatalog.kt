package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GridPosition

/**
 * Fixed catalog of canonical shape_board shapes, each defined as normalized cell
 * offsets (minimum row and column are both 0). Every shape spans at most nine cells,
 * so a 5x5 or larger square board can host every shape somewhere.
 */
enum class ShapeId(vararg offsets: Pair<Int, Int>) {
    SINGLE(0 to 0),
    DUO(0 to 0, 0 to 1),
    TRIO(0 to 0, 0 to 1, 0 to 2),
    QUAD(0 to 0, 0 to 1, 0 to 2, 0 to 3),
    QUINT(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4),
    SQUARE2(0 to 0, 0 to 1, 1 to 0, 1 to 1),
    SQUARE3(0 to 0, 0 to 1, 0 to 2, 1 to 0, 1 to 1, 1 to 2, 2 to 0, 2 to 1, 2 to 2),
    CORNER3(0 to 0, 0 to 1, 1 to 0),
    CORNER5(0 to 0, 0 to 1, 0 to 2, 1 to 0, 2 to 0),
    T4(0 to 0, 0 to 1, 0 to 2, 1 to 1),
    ;

    val baseCells: Set<GridPosition> = offsets.map { GridPosition(it.first, it.second) }.toSet()
}

/**
 * Pure transform table for the catalog: the four quarter-turn rotations, clockwise,
 * each normalized back to a zero-based top-left. Flips are not part of the rules.
 *
 * The table is precomputed once, so [transformed] always returns an equal footprint
 * for the same (shape, rotation) pair on every JVM.
 */
object ShapeCatalog {
    const val MAX_ROTATION = 3

    val all: List<ShapeId> = ShapeId.entries.toList()

    private val cache: Map<Pair<ShapeId, Int>, Set<GridPosition>> = buildMap {
        for (shape in all) {
            var current = shape.baseCells
            for (rotation in 0..MAX_ROTATION) {
                put(shape to rotation, current)
                current = rotate(current)
            }
        }
    }

    /** Complete transformed footprint of [shape] after [rotation] quarter turns. */
    fun transformed(shape: ShapeId, rotation: Int): Set<GridPosition> {
        require(rotation in 0..MAX_ROTATION) { "rotation must be in 0..$MAX_ROTATION, was $rotation" }
        return cache.getValue(shape to rotation)
    }

    /** All distinct orientations of [shape] in stable rotation order. */
    fun orientations(shape: ShapeId): List<Set<GridPosition>> =
        (0..MAX_ROTATION).map { transformed(shape, it) }.distinct()

    private fun rotate(cells: Set<GridPosition>): Set<GridPosition> {
        val maxRow = cells.maxOf { it.row }
        val rotated = cells.map { GridPosition(it.column, maxRow - it.row) }.toSet()
        val minRow = rotated.minOf { it.row }
        val minColumn = rotated.minOf { it.column }
        return rotated.map { GridPosition(it.row - minRow, it.column - minColumn) }.toSet()
    }
}
