package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GranularSandPhysicsTest {

    private val physics = GranularSandPhysics()

    private fun gridOf(width: Int, height: Int, cells: Map<Pair<Int, Int>, Int>): PixelGrid {
        val pixels = MutableList<ColorId?>(width * height) { null }
        for ((cell, color) in cells) {
            pixels[cell.first * width + cell.second] = ColorId(color)
        }
        return PixelGrid(width, height, pixels)
    }

    private fun mirrorHorizontally(grid: PixelGrid): PixelGrid {
        val mirrored = MutableList<ColorId?>(grid.pixels.size) { null }
        for (row in 0 until grid.height) {
            for (col in 0 until grid.width) {
                mirrored[row * grid.width + (grid.width - 1 - col)] = grid.pixels[row * grid.width + col]
            }
        }
        return PixelGrid(grid.width, grid.height, mirrored)
    }

    @Test
    fun `grain falls vertically to the floor`() {
        val grid = gridOf(4, 6, mapOf((0 to 1) to 1))
        val settled = physics.settle(grid)
        assertEquals(ColorId(1), settled.pixels[5 * 4 + 1])
        assertEquals(1, settled.pixels.count { it != null })
    }

    @Test
    fun `grain tumbles diagonally when blocked straight down`() {
        // Grain directly above a wall; it must slip diagonally past it.
        val walls = BooleanArray(5 * 5) { false }
        walls[2 * 5 + 2] = true
        val grid = gridOf(5, 5, mapOf((1 to 2) to 1))
        val step = physics.stepOnce(grid, stepIndex = 0, walls = walls)
        // Parity 0 prefers down-left.
        assertEquals(ColorId(1), step.grid.pixels[2 * 5 + 1])
        assertNull(step.grid.pixels[1 * 5 + 2])
    }

    @Test
    fun `grain respects walls on the diagonal`() {
        // Wall straight below and down-left; only down-right is open.
        val walls = BooleanArray(4 * 4) { false }
        walls[1 * 4 + 1] = true
        walls[1 * 4 + 0] = true
        val grid = gridOf(4, 4, mapOf((0 to 1) to 1))
        val step = physics.stepOnce(grid, stepIndex = 0, walls = walls)
        assertEquals(ColorId(1), step.grid.pixels[1 * 4 + 2])
    }

    @Test
    fun `alternating parity mirrors the outcome`() {
        // Mirror-symmetric obstacle setups must produce mirror-symmetric results
        // when the parity selects the opposite primary diagonal.
        val left = gridOf(5, 5, mapOf((0 to 1) to 1))
        val leftWalls = BooleanArray(25) { false }.also { it[1 * 5 + 1] = true }
        val right = mirrorHorizontally(left)
        val rightWalls = BooleanArray(25) { false }.also { it[1 * 5 + 3] = true }

        val leftAfter = physics.stepOnce(left, stepIndex = 0, walls = leftWalls).grid
        val rightAfter = physics.stepOnce(right, stepIndex = 1, walls = rightWalls).grid
        assertEquals(mirrorHorizontally(leftAfter), rightAfter)
    }

    @Test
    fun `settle conserves every grain color exactly`() {
        // Deterministic scatter of three colors.
        val cells = mutableMapOf<Pair<Int, Int>, Int>()
        var color = 1
        for (row in 0 until 4) {
            for (col in 0 until 6) {
                if ((row * 7 + col * 3) % 3 == 0) {
                    cells[row to col] = color
                    color = color % 3 + 1
                }
            }
        }
        val grid = gridOf(6, 8, cells)
        val settled = physics.settle(grid)
        for (c in 1..3) {
            assertEquals("color $c", grid.count(ColorId(c)), settled.count(ColorId(c)))
        }
    }

    @Test
    fun `settle produces a quiescent grid`() {
        val grid = gridOf(5, 8, mapOf((0 to 2) to 1, (1 to 2) to 2, (0 to 4) to 3))
        val settled = physics.settle(grid)
        assertEquals(0, physics.stepOnce(settled).movedCount)
    }

    @Test
    fun `spans detects a bridge touching both edges`() {
        val cells = (0 until 6).associate { (3 to it) to 2 }
        val spans = physics.findLeftToRightColorSpans(gridOf(6, 4, cells))
        assertEquals((0 until 6).map { 3 * 6 + it }.toSet(), spans)
    }

    @Test
    fun `spans rejects a region that misses one edge`() {
        val cells = (0 until 5).associate { (3 to it) to 2 } // touches col 0 but not col 5
        assertTrue(physics.findLeftToRightColorSpans(gridOf(6, 4, cells)).isEmpty())
    }

    @Test
    fun `spans handles multiple colors independently`() {
        // Top row bridges in color 1, bottom row bridges in color 2; both must be reported.
        val cells = buildMap {
            for (col in 0 until 6) put(0 to col, 1)
            for (col in 0 until 6) put(3 to col, 2)
        }
        val spans = physics.findLeftToRightColorSpans(gridOf(6, 4, cells))
        assertEquals((0 until 6).map { it }.toSet() + (0 until 6).map { 3 * 6 + it }.toSet(), spans)
    }

    @Test
    fun `spans ignores diagonal-only connections`() {
        // Checkerboard of same-colored grains touching only diagonally: no 4-connected span.
        val cells = mapOf(0 to 0 to 1, 1 to 1 to 1, 2 to 2 to 1, 3 to 3 to 1)
        assertTrue(physics.findLeftToRightColorSpans(gridOf(4, 4, cells)).isEmpty())
    }

    @Test
    fun `clearIndices empties only the given indices`() {
        val grid = gridOf(3, 2, mapOf((0 to 0) to 1, (0 to 1) to 2, (1 to 2) to 3))
        val cleared = physics.clearIndices(grid, setOf(0, 5))
        assertNull(cleared.pixels[0])
        assertEquals(ColorId(2), cleared.pixels[1])
        assertNull(cleared.pixels[5])
        assertEquals(1, cleared.pixels.count { it != null })
    }
}
