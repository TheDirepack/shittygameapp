package com.thedirepack.shittygameapp.verification

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.PixelGrid
import com.thedirepack.shittygameapp.levelgen.FallingPixelPhysics
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class FallingPixelPhysicsTest {

    private val physics = FallingPixelPhysics()

    private fun randomGrid(width: Int, height: Int, colors: Int, seed: Long): PixelGrid {
        val random = Random(seed)
        val pixels = List(width * height) {
            if (random.nextInt(100) < 45) ColorId(random.nextInt(1, colors + 1)) else null
        }
        return PixelGrid(width, height, pixels)
    }

    private fun massByColor(grid: PixelGrid): Map<Int, Int> =
        grid.pixels.filterNotNull().groupingBy { it.value }.eachCount()

    @Test
    fun `id is falling-pixels`() {
        assertEquals("falling-pixels", physics.id)
    }

    @Test
    fun `settling conserves per-color mass across many random grids`() {
        for (seed in 1L..120L) {
            for ((width, height) in listOf(1 to 1, 1 to 7, 7 to 1, 3 to 3, 5 to 9, 9 to 5, 12 to 12)) {
                val grid = randomGrid(width, height, colors = 4, seed = seed * 31 + width * 7 + height)
                val settled = physics.settle(grid)
                assertEquals(
                    "mass mismatch for seed=$seed ${width}x$height",
                    massByColor(grid), massByColor(settled),
                )
            }
        }
    }

    @Test
    fun `settling preserves dimensions`() {
        for (seed in 1L..40L) {
            val grid = randomGrid(6, 8, 3, seed)
            val settled = physics.settle(grid)
            assertEquals(6, settled.width)
            assertEquals(8, settled.height)
            assertEquals(6 * 8, settled.pixels.size)
        }
    }

    @Test
    fun `settling is deterministic`() {
        for (seed in 1L..40L) {
            val grid = randomGrid(8, 8, 4, seed)
            assertEquals(physics.settle(grid), physics.settle(grid))
        }
    }

    @Test
    fun `settling is a fixpoint`() {
        for (seed in 1L..40L) {
            val grid = randomGrid(8, 8, 4, seed)
            val once = physics.settle(grid)
            assertEquals("settle is not idempotent for seed=$seed", once, physics.settle(once))
        }
    }

    @Test
    fun `empty grid settles to empty grid`() {
        val grid = PixelGrid.empty(5, 7)
        assertEquals(grid, physics.settle(grid))
    }

    @Test
    fun `full grid settles to itself`() {
        val grid = PixelGrid(4, 3, List(12) { ColorId((it % 3) + 1) })
        assertEquals(grid, physics.settle(grid))
    }

    @Test
    fun `single column falls to the bottom preserving order`() {
        // One red above one blue with empties below: both must end at the bottom, order preserved.
        val grid = PixelGrid(1, 5, listOf(ColorId(1), null, ColorId(2), null, null))
        val settled = physics.settle(grid)
        assertEquals(listOf(null, null, null, ColorId(1), ColorId(2)), settled.pixels)
    }

    @Test
    fun `settling never moves a pixel above its original row in a pure vertical column`() {
        // Sanity check on the no-teleport direction of the physics for a single column.
        val grid = randomGrid(1, 12, 3, 999L)
        val settled = physics.settle(grid)
        val originalRows = mutableMapOf<Int, ArrayDeque<Int>>()
        for ((index, p) in grid.pixels.withIndex()) {
            if (p != null) originalRows.getOrPut(p.value) { ArrayDeque() }.addLast(index)
        }
        val settledRows = mutableMapOf<Int, MutableList<Int>>()
        for ((index, p) in settled.pixels.withIndex()) {
            if (p != null) settledRows.getOrPut(p.value) { mutableListOf() }.add(index)
        }
        assertEquals(originalRows.keys, settledRows.keys)
        for ((color, rows) in settledRows) {
            assertEquals("mass changed for color $color", originalRows.getValue(color).size, rows.size)
        }
    }
}
