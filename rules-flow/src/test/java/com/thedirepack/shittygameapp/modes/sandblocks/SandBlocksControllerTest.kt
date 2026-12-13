package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SandBlocksControllerTest {

    private fun grainCount(grid: PixelGrid): Int = grid.pixels.count { it != null }

    @Test
    fun `moveHorizontal clamps at both edges`() {
        val controller = SandBlocksController(seed = 42L)
        val startX = controller.state.activePiece!!.gridX

        controller.moveHorizontal(-1000)
        assertEquals(startX, controller.state.activePiece!!.gridX) // blocked move is a no-op

        // Repeated single-cell moves stop at the left wall, never past it.
        repeat(20) { controller.moveHorizontal(-1) }
        assertTrue(controller.state.activePiece!!.gridX >= 0)
        val leftmost = controller.state.activePiece!!.gridX
        controller.moveHorizontal(-1)
        assertEquals(leftmost, controller.state.activePiece!!.gridX)

        repeat(40) { controller.moveHorizontal(1) }
        val piece = controller.state.activePiece!!
        val maxCol = SandBlocksPieces.rotatedCells(piece.shapeIndex, piece.rotation).maxOf { it.column } + 1
        assertTrue(piece.gridX + maxCol * controller.grainScale <= controller.width)
    }

    @Test
    fun `moveHorizontal shifts by exactly one tetromino cell`() {
        val controller = SandBlocksController(seed = 42L)
        val before = controller.state.activePiece!!.gridX
        controller.moveHorizontal(1)
        assertEquals(before + controller.grainScale, controller.state.activePiece!!.gridX)
    }

    @Test
    fun `rotate cycles through four orientations and restores the original`() {
        val controller = SandBlocksController(seed = 7L)
        val original = controller.state.activePiece!!
        val originalCells = SandBlocksPieces.rotatedCells(original.shapeIndex, original.rotation)
        repeat(4) { controller.rotate() }
        val restored = controller.state.activePiece!!
        assertEquals(original.rotation, restored.rotation)
        assertEquals(originalCells, SandBlocksPieces.rotatedCells(restored.shapeIndex, restored.rotation))
    }

    @Test
    fun `hard drop dissolves the piece into exactly four cells of grains`() {
        val controller = SandBlocksController(seed = 123L)
        assertEquals(0, grainCount(controller.state.grid))
        val color = controller.state.activePiece!!.color

        controller.hardDrop()

        val grid = controller.state.grid
        assertEquals(4 * controller.grainScale * controller.grainScale, grainCount(grid))
        assertEquals(4 * controller.grainScale * controller.grainScale, grid.count(color))
        // Next piece spawns at top after hardDrop settles the dissolved grains.
        assertNotNull(controller.state.activePiece)
        assertEquals(0, controller.state.activePiece!!.gridY)
    }

    @Test
    fun `sand settles to the floor after hard drop`() {
        val controller = SandBlocksController(seed = 99L)
        controller.hardDrop()
        repeat(10) { controller.step() }
        // Lowest grains must rest on the floor row.
        val lowest = controller.state.grid.pixels.indices
            .filter { controller.state.grid.pixels[it] != null }
            .maxOf { it / controller.width }
        assertEquals(controller.height - 1, lowest)
    }

    @Test
    fun `a completed left-to-right color bridge is flashed, cleared and scored`() {
        // Hand-build a state with a full-width color-1 bridge on the bottom row,
        // no active piece, and no flash pending.
        val width = 40
        val height = 64
        val pixels = MutableList<ColorId?>(width * height) { null }
        for (col in 0 until width) {
            pixels[(height - 1) * width + col] = ColorId(1)
        }
        val restored = SandBlocksState(
            width = width,
            height = height,
            grainScale = 4,
            grid = PixelGrid(width, height, pixels),
            activePiece = null,
            nextShapeIndex = 0,
            nextColor = ColorId(2),
            score = 0,
            linesCleared = 0,
            stepCount = 0,
            rngState = 0x123456789L,
        )
        val controller = SandBlocksController(seed = 1L, restoredState = restored)

        val flashStep = controller.step()
        assertEquals(width, flashStep.flashingIndices.size)
        assertTrue(flashStep.flashTicksRemaining > 0)

        // Run out the flash countdown.
        repeat(flashStep.flashTicksRemaining) { controller.step() }

        val cleared = controller.state
        assertTrue(cleared.flashingIndices.isEmpty())
        assertEquals(0, cleared.grid.count(ColorId(1)))
        assertTrue("score must increase", cleared.score > 0)
        assertEquals(1, cleared.linesCleared)
    }

    @Test
    fun `top out sets outcome LOST`() {
        // Fill the field with vertical stripes: no 4-connected same-color region can span
        // the width, and there is no room to spawn a piece.
        val width = 40
        val height = 64
        val pixels = MutableList<ColorId?>(width * height) { null }
        for (row in 0 until height) {
            for (col in 0 until width) {
                pixels[row * width + col] = ColorId(1 + col % 4)
            }
        }
        val restored = SandBlocksState(
            width = width,
            height = height,
            grainScale = 4,
            grid = PixelGrid(width, height, pixels),
            activePiece = null,
            nextShapeIndex = 0,
            nextColor = ColorId(1),
            rngState = 0xABCDEF1L,
        )
        val controller = SandBlocksController(seed = 1L, restoredState = restored)
        val result = controller.step()
        assertEquals(Outcome.LOST, result.outcome)
    }

    @Test
    fun `same seed replays identically`() {
        fun play(): SandBlocksState {
            val controller = SandBlocksController(seed = 2024L)
            repeat(3) {
                controller.moveHorizontal(1)
                controller.step()
            }
            controller.rotate()
            controller.hardDrop()
            repeat(12) { controller.step() }
            return controller.state
        }

        val first = play()
        val second = play()
        assertEquals(first.grid, second.grid)
        assertEquals(first.score, second.score)
        assertEquals(first.stepCount, second.stepCount)
        assertEquals(first.rngState, second.rngState)
    }

    @Test
    fun `spawn after hard drop produces the next piece`() {
        val controller = SandBlocksController(seed = 555L)
        controller.hardDrop()
        controller.step()
        assertNotNull(controller.state.activePiece)
    }
}
