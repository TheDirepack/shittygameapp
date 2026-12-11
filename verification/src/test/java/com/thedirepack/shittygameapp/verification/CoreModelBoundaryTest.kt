package com.thedirepack.shittygameapp.verification

import com.thedirepack.shittygameapp.core.ActiveJob
import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GameState
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.PixelGrid
import com.thedirepack.shittygameapp.core.SourceContainer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Boundary checks on the shared models the ant-art adapter and the session restore
 * path rely on: grid access bounds, grid construction bounds, and the state
 * invariants that keep a source in exactly one place.
 */
class CoreModelBoundaryTest {

    private fun pixels(width: Int, height: Int) = MutableList<ColorId?>(width * height) { null }

    private val red = ColorId(1)

    @Test
    fun `grid get returns the pixel inside bounds and refuses the outside`() {
        val grid = PixelGrid(3, 2, gridOf(3, 2, "123", "321"))
        assertEquals(red, grid.get(GridPosition(0, 0)))
        assertEquals(ColorId(2), grid.get(GridPosition(0, 1)))
        assertEquals(red, grid.get(GridPosition(1, 2)))
        for (position in listOf(
            GridPosition(-1, 0), GridPosition(0, -1),
            GridPosition(2, 0), GridPosition(0, 3), GridPosition(1, 3),
        )) {
            assertThrows("$position must be out of bounds", IllegalArgumentException::class.java) {
                grid.get(position)
            }
        }
    }

    @Test
    fun `empty grid and mass helpers agree`() {
        val empty = PixelGrid.empty(2, 3)
        assertTrue(empty.isEmpty())
        assertEquals(6, empty.pixels.size)
        val grid = PixelGrid(2, 2, gridOf(2, 2, "12", "21"))
        assertEquals(2, grid.count(red))
        assertEquals(2, grid.count(ColorId(2)))
        assertEquals(0, grid.count(ColorId(3)))
        assertTrue(!grid.isEmpty())
    }

    @Test
    fun `grid construction refuses zero, negative, and mismatched dimensions`() {
        assertThrows(IllegalArgumentException::class.java) { PixelGrid(0, 1, pixels(0, 1)) }
        assertThrows(IllegalArgumentException::class.java) { PixelGrid(1, 0, pixels(1, 0)) }
        assertThrows(IllegalArgumentException::class.java) { PixelGrid(-1, 1, pixels(-1, 1)) }
        assertThrows(IllegalArgumentException::class.java) { PixelGrid(1, -1, pixels(1, -1)) }
        assertThrows(IllegalArgumentException::class.java) { PixelGrid(2, 2, List(3) { null }) }
    }

    @Test
    fun `state refuses a non-positive slot count and an overbooked slot area`() {
        val grid = PixelGrid(1, 1, gridOf(1, 1, "1"))
        assertThrows(IllegalArgumentException::class.java) {
            GameState(grid, emptyList(), emptyList(), maxActiveSlots = 0)
        }
        val jobs = listOf(ActiveJob("a", red, 1), ActiveJob("b", red, 1))
        assertThrows(IllegalArgumentException::class.java) {
            GameState(grid, emptyList(), jobs, maxActiveSlots = 1)
        }
        GameState(grid, emptyList(), jobs, maxActiveSlots = 2)
    }

    @Test
    fun `a queued source never also appears as an active job`() {
        val grid = PixelGrid(1, 1, gridOf(1, 1, "1"))
        val queued = SourceContainer("shared", red, 1)
        assertThrows(IllegalArgumentException::class.java) {
            GameState(grid, listOf(queued), listOf(ActiveJob("shared", red, 1)), maxActiveSlots = 2)
        }
        // A distinct id on the job side is fine even for the same color.
        GameState(grid, listOf(queued), listOf(ActiveJob("other", red, 1)), maxActiveSlots = 2)
    }

    @Test
    fun `duplicate queued source ids and duplicate job ids are refused`() {
        val grid = PixelGrid(1, 1, gridOf(1, 1, "1"))
        assertThrows(IllegalArgumentException::class.java) {
            GameState(
                target = grid,
                queuedSources = listOf(SourceContainer("dup", red, 1), SourceContainer("dup", ColorId(2), 1)),
                activeJobs = emptyList(),
                maxActiveSlots = 2,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            GameState(
                target = grid,
                queuedSources = emptyList(),
                activeJobs = listOf(ActiveJob("dup", red, 1), ActiveJob("dup", ColorId(2), 1)),
                maxActiveSlots = 2,
            )
        }
    }

    @Test
    fun `sources, jobs, and colors require positive values and non-blank ids`() {
        assertThrows(IllegalArgumentException::class.java) { SourceContainer("a", red, 0) }
        assertThrows(IllegalArgumentException::class.java) { ActiveJob("a", red, 0) }
        assertThrows(IllegalArgumentException::class.java) { SourceContainer("", red, 1) }
        assertThrows(IllegalArgumentException::class.java) { ActiveJob("", red, 1) }
        assertThrows(IllegalArgumentException::class.java) { ColorId(0) }
        assertEquals("a", SourceContainer("a", red, 1).id)
        assertEquals(1, SourceContainer("a", red, 1).quota)
    }
}