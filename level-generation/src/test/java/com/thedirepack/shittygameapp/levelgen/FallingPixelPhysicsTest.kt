package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.PixelGrid
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FallingPixelPhysicsTest {
    private val physics = FallingPixelPhysics()

    @Test fun exposesStableIdentity() {
        assertEquals("falling-pixels", physics.id)
    }

    @Test fun conservesEveryColor() {
        val rng = Random(987654321L)
        repeat(200) {
            val grid = randomGrid(rng)
            val settled = physics.settle(grid)
            for (value in 1..6) {
                val expected = grid.pixels.count { it?.value == value }
                val actual = settled.pixels.count { it?.value == value }
                assertEquals("color $value", expected, actual)
            }
        }
    }

    @Test fun settlesIntoBottomPackedColumns() {
        val rng = Random(1234L)
        repeat(200) {
            val settled = physics.settle(randomGrid(rng))
            for (column in 0 until settled.width) {
                var seenPixel = false
                for (row in 0 until settled.height) {
                    val pixel = settled.get(GridPosition(row, column))
                    if (pixel != null) {
                        seenPixel = true
                    } else {
                        assertFalse("gap below a pixel at row $row column $column", seenPixel)
                    }
                }
            }
        }
    }

    @Test fun isDeterministicAndIdempotent() {
        val rng = Random(555L)
        repeat(100) {
            val grid = randomGrid(rng)
            val once = physics.settle(grid)
            assertEquals(once, physics.settle(grid))
            assertEquals(once, physics.settle(once))
        }
    }

    @Test fun keepsVerticalOrderWithinColumns() {
        val rng = Random(777L)
        repeat(100) {
            val grid = randomGrid(rng)
            val settled = physics.settle(grid)
            for (column in 0 until grid.width) {
                val expected = (0 until grid.height).mapNotNull { grid.get(GridPosition(it, column))?.value }
                val actual = (0 until grid.height).mapNotNull { settled.get(GridPosition(it, column))?.value }
                assertEquals("column $column", expected, actual)
            }
        }
    }

    @Test fun handlesEdgeGrids() {
        val empty = PixelGrid.empty(4, 3)
        assertEquals(empty, physics.settle(empty))
        val full = PixelGrid(3, 2, List(6) { ColorId(1 + it % 3) })
        assertEquals(full, physics.settle(full))
    }

    private fun randomGrid(rng: Random): PixelGrid {
        val width = 1 + rng.nextInt(16)
        val height = 1 + rng.nextInt(16)
        val pixels = MutableList<ColorId?>(width * height) {
            if (rng.nextInt(4) == 0) null else ColorId(1 + rng.nextInt(6))
        }
        return PixelGrid(width, height, pixels)
    }
}
