package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GridPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeBoardRulesTest {

    @Test
    fun `placement cells anchor the normalized footprint top-left at the anchor`() {
        val footprint = ShapeCatalog.transformed(ShapeId.TRIO, 0)
        assertEquals(
            cells(2 to 3, 2 to 4, 2 to 5),
            ShapeBoardRules.placementCells(footprint, GridPosition(2, 3)),
        )

        val vertical = ShapeCatalog.transformed(ShapeId.DUO, 1)
        assertEquals(
            cells(4 to 1, 5 to 1),
            ShapeBoardRules.placementCells(vertical, GridPosition(4, 1)),
        )
    }

    @Test
    fun `allInside rejects footprints crossing any boundary`() {
        val grid = ShapeBoardGrid.empty(5)
        assertTrue(ShapeBoardRules.allInside(grid, cells(4 to 4)))
        assertFalse(ShapeBoardRules.allInside(grid, cells(5 to 0, 0 to 0)))
        assertFalse(ShapeBoardRules.allInside(grid, cells(0 to 5)))
        assertFalse(ShapeBoardRules.allInside(grid, cells(-1 to 0)))
        assertFalse(ShapeBoardRules.allInside(grid, cells(0 to -1)))
    }

    @Test
    fun `canPlace requires the complete footprint to be inside and free`() {
        val grid = ShapeBoardGrid(5, cells(2 to 2))
        assertTrue(ShapeBoardRules.canPlace(grid, cells(0 to 0, 0 to 1)))
        assertFalse("occupied target cell must reject", ShapeBoardRules.canPlace(grid, cells(2 to 2)))
        assertFalse("partial overlap must reject", ShapeBoardRules.canPlace(grid, cells(2 to 1, 2 to 2)))
        assertFalse("out of bounds must reject", ShapeBoardRules.canPlace(grid, cells(4 to 4, 5 to 4)))
    }

    @Test
    fun `full rows and columns are detected independently`() {
        val occupied = cells(
            2 to 0, 2 to 1, 2 to 2, 2 to 3, 2 to 4, // complete row 2
            0 to 3, 1 to 3, 3 to 3, 4 to 3, // column 3 missing only (2,3) which row 2 supplies
        )
        val grid = ShapeBoardGrid(5, occupied)
        assertEquals(listOf(2), ShapeBoardRules.fullRows(grid))
        assertEquals(listOf(3), ShapeBoardRules.fullColumns(grid))
    }

    @Test
    fun `cleared cells count a row and column intersection exactly once`() {
        val grid = ShapeBoardGrid.empty(5)
        val cleared = ShapeBoardRules.clearedCells(grid, listOf(2), listOf(3))

        assertEquals("5 row cells + 5 column cells - 1 shared cell", 9, cleared.size)
        assertTrue(cleared.contains(GridPosition(2, 3)))
        assertEquals("the intersection cell must appear once", 1, cleared.count { it == GridPosition(2, 3) })

        val both = ShapeBoardRules.clearedCells(grid, listOf(0, 1), listOf(0, 4))
        assertEquals(2 * 5 + 2 * 5 - 4, both.size)
    }

    @Test
    fun `firstFit scans rotations outer and anchors row-major`() {
        val empty = ShapeBoardGrid.empty(5)
        val placement = ShapeBoardRules.firstFit(empty, ShapeId.DUO)
        assertEquals(0, placement!!.rotation)
        assertEquals(0, placement.row)
        assertEquals(0, placement.column)
        assertEquals(cells(0 to 0, 0 to 1), placement.cells)
    }

    @Test
    fun `firstFit skips occupied rows and falls through to lower rows`() {
        val grid = ShapeBoardGrid(5, cells(0 to 0, 0 to 1))
        val placement = ShapeBoardRules.firstFit(grid, ShapeId.QUINT)!!

        assertEquals("1x5 bar cannot fit row 0 with two cells taken", 1, placement.row)
        assertEquals(0, placement.column)
        assertEquals(0, placement.rotation)
    }

    @Test
    fun `firstFit rotates when no horizontal anchor works`() {
        // A vertical corridor in column 4 across rows 1..4: TRIO must rotate.
        val occupied = cells(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4) +
            cells(
                1 to 0, 1 to 1, 1 to 2, 1 to 3,
                2 to 0, 2 to 1, 2 to 2, 2 to 3,
                3 to 0, 3 to 1, 3 to 2, 3 to 3,
                4 to 0, 4 to 1, 4 to 2, 4 to 3,
            )
        val grid = ShapeBoardGrid(5, occupied)
        val placement = ShapeBoardRules.firstFit(grid, ShapeId.TRIO)!!
        assertEquals(1, placement.rotation)
        assertEquals(cells(1 to 4, 2 to 4, 3 to 4), placement.cells)
    }

    @Test
    fun `firstFit returns null when the shape fits nowhere`() {
        // These four cells hit every 3x3 window of a 5x5 grid.
        val grid = ShapeBoardGrid(5, cells(1 to 1, 1 to 4, 4 to 1, 4 to 4))
        assertNull(ShapeBoardRules.firstFit(grid, ShapeId.SQUARE3))
        assertTrue("single cells still fit", ShapeBoardRules.fitsAnywhere(grid, ShapeId.SINGLE))
    }

    @Test
    fun `fitsAnywhere mirrors firstFit`() {
        val grid = ShapeBoardGrid(5, cells(1 to 1, 1 to 4, 4 to 1, 4 to 4))
        assertFalse(ShapeBoardRules.fitsAnywhere(grid, ShapeId.SQUARE3))
        assertTrue(ShapeBoardRules.fitsAnywhere(grid, ShapeId.SQUARE2))
        assertTrue(ShapeBoardRules.fitsAnywhere(grid, ShapeId.CORNER3))
    }
}
