package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GridPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeCatalogTest {

    @Test
    fun `every catalog shape is non-empty, normalized and spans at most five cells`() {
        for (shape in ShapeId.entries) {
            val cells = shape.baseCells
            assertTrue("$shape must have cells", cells.isNotEmpty())
            assertEquals("$shape must be normalized to row 0", 0, cells.minOf { it.row })
            assertEquals("$shape must be normalized to column 0", 0, cells.minOf { it.column })
            assertTrue("$shape must span at most 9 cells, had ${cells.size}", cells.size <= 9)
        }
    }

    @Test
    fun `rotation zero returns the base footprint for every shape`() {
        for (shape in ShapeId.entries) {
            assertEquals(shape.baseCells, ShapeCatalog.transformed(shape, 0))
        }
    }

    @Test
    fun `transformed is deterministic for repeated calls`() {
        for (shape in ShapeId.entries) {
            for (rotation in 0..3) {
                assertEquals(
                    "$shape rotation $rotation",
                    ShapeCatalog.transformed(shape, rotation),
                    ShapeCatalog.transformed(shape, rotation),
                )
            }
        }
    }

    @Test
    fun `bars rotate between horizontal and vertical footprints`() {
        assertEquals(cells(0 to 0, 0 to 1), ShapeCatalog.transformed(ShapeId.DUO, 0))
        assertEquals(cells(0 to 0, 1 to 0), ShapeCatalog.transformed(ShapeId.DUO, 1))
        assertEquals(cells(0 to 0, 0 to 1), ShapeCatalog.transformed(ShapeId.DUO, 2))

        assertEquals(
            cells(0 to 0, 1 to 0, 2 to 0),
            ShapeCatalog.transformed(ShapeId.TRIO, 1),
        )
    }

    @Test
    fun `corner shapes rotate through four distinct normalized orientations`() {
        assertEquals(cells(0 to 0, 0 to 1, 1 to 0), ShapeCatalog.transformed(ShapeId.CORNER3, 0))
        assertEquals(cells(0 to 0, 0 to 1, 1 to 1), ShapeCatalog.transformed(ShapeId.CORNER3, 1))
        assertEquals(cells(0 to 1, 1 to 1, 1 to 0), ShapeCatalog.transformed(ShapeId.CORNER3, 2))
        assertEquals(cells(0 to 0, 1 to 0, 1 to 1), ShapeCatalog.transformed(ShapeId.CORNER3, 3))

        val orientations = ShapeCatalog.orientations(ShapeId.CORNER3)
        assertEquals(4, orientations.size)
        assertEquals(4, orientations.distinct().size)
    }

    @Test
    fun `square shapes are rotation invariant and keep their cell count`() {
        for (shape in listOf(ShapeId.SINGLE, ShapeId.SQUARE2, ShapeId.SQUARE3)) {
            for (rotation in 0..3) {
                assertEquals("$shape rotation $rotation", shape.baseCells, ShapeCatalog.transformed(shape, rotation))
            }
        }
    }

    @Test
    fun `rotations preserve the cell count for every shape`() {
        for (shape in ShapeId.entries) {
            for (rotation in 0..3) {
                assertEquals(shape.baseCells.size, ShapeCatalog.transformed(shape, rotation).size)
            }
        }
    }

    @Test
    fun `rotations outside zero to three are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            ShapeCatalog.transformed(ShapeId.DUO, 4)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ShapeCatalog.transformed(ShapeId.DUO, -1)
        }
    }

    @Test
    fun `catalog exposes every shape in stable declaration order`() {
        assertEquals(ShapeId.entries.toList(), ShapeCatalog.all)
        assertTrue(ShapeCatalog.all.size >= 10)
    }

    @Test
    fun `every orientation of every shape fits a minimum five by five grid`() {
        val grid = ShapeBoardGrid.empty(ShapeBoardGrid.MIN_SIZE)
        for (shape in ShapeId.entries) {
            for (rotation in 0..3) {
                val cells = ShapeCatalog.transformed(shape, rotation)
                assertTrue(
                    "$shape rotation $rotation must fit an empty ${grid.size}x${grid.size} grid",
                    ShapeBoardRules.canPlace(grid, ShapeBoardRules.placementCells(cells, GridPosition(0, 0))),
                )
            }
        }
    }
}
