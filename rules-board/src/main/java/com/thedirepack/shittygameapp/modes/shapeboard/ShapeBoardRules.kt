package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import com.thedirepack.shittygameapp.mechanics.grid.GridOccupancyEngine

/**
 * Pure grid geometry for shape_board: footprint anchoring, occupancy checks and
 * complete-line detection/clearing.
 *
 * INTEGRATION SEAM (docs/MECHANICS_API.md): this object is the only raw occupancy and
 * line geometry in this package, kept separate from the bag ([ShapeBag]), scoring
 * ([ShapeBoardScoring]) and outcome ([ShapeBoardOutcome]) policies on purpose. When
 * mechanics-grid is wired into rules-board, its GridOccupancyEngine replaces the
 * placement/removal helpers here while the policies and the controller composition
 * stay unchanged.
 */
object ShapeBoardRules {

    /** Board cells covered by [footprint] anchored so its top-left cell lands on [anchor]. */
    fun placementCells(footprint: Set<GridPosition>, anchor: GridPosition): Set<GridPosition> =
        footprint.map { GridPosition(anchor.row + it.row, anchor.column + it.column) }.toSet()

    fun allInside(grid: ShapeBoardGrid, cells: Set<GridPosition>): Boolean = cells.all(grid::contains)

    /** The complete footprint fits: canonical occupancy validation plus grid bounds. */
    fun canPlace(grid: ShapeBoardGrid, cells: Set<GridPosition>): Boolean {
        if (!allInside(grid, cells)) return false
        val occupancy = GridOccupancyEngine(
            GridBoard(
                width = grid.size,
                height = grid.size,
                items = grid.occupied.map { GridItem("cell-${it.row}-${it.column}", setOf(it), it) },
            ),
        )
        return occupancy.canPlace(GridItem("candidate", cells, GridPosition(0, 0)), cells)
    }

    /**
     * First legal placement of [shape] in stable order — rotations 0..3 outer, anchors
     * row-major from the top-left — or null when the shape fits nowhere.
     */
    fun firstFit(grid: ShapeBoardGrid, shape: ShapeId): Placement? {
        for (rotation in 0..ShapeCatalog.MAX_ROTATION) {
            val footprint = ShapeCatalog.transformed(shape, rotation)
            for (row in 0 until grid.size) {
                for (column in 0 until grid.size) {
                    val cells = placementCells(footprint, GridPosition(row, column))
                    if (canPlace(grid, cells)) return Placement(shape, rotation, row, column, cells)
                }
            }
        }
        return null
    }

    fun fitsAnywhere(grid: ShapeBoardGrid, shape: ShapeId): Boolean = firstFit(grid, shape) != null

    /** Indices of completely occupied rows in ascending order. */
    fun fullRows(grid: ShapeBoardGrid): List<Int> =
        (0 until grid.size).filter { row -> (0 until grid.size).all { column -> GridPosition(row, column) in grid.occupied } }

    /** Indices of completely occupied columns in ascending order. */
    fun fullColumns(grid: ShapeBoardGrid): List<Int> =
        (0 until grid.size).filter { column -> (0 until grid.size).all { row -> GridPosition(row, column) in grid.occupied } }

    /**
     * Union of the cells of [rows] and [columns]: a cell at a row/column intersection
     * appears exactly once, so shared cells are never double-processed on clear.
     */
    fun clearedCells(grid: ShapeBoardGrid, rows: List<Int>, columns: List<Int>): Set<GridPosition> {
        val cells = LinkedHashSet<GridPosition>()
        for (row in rows) {
            for (column in 0 until grid.size) cells += GridPosition(row, column)
        }
        for (column in columns) {
            for (row in 0 until grid.size) cells += GridPosition(row, column)
        }
        return cells
    }

    /** Immutable placement decision: shape, rotation, anchor and the exact covered cells. */
    data class Placement(
        val shapeId: ShapeId,
        val rotation: Int,
        val row: Int,
        val column: Int,
        val cells: Set<GridPosition>,
    )
}
