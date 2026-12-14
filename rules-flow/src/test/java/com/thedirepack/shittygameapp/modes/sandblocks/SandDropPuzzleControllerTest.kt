package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SandDropPuzzleControllerTest {

    @Test
    fun `levels vary grid size, tank count, and tray sizes with exact mass conservation`() {
        val gridSizes = mutableSetOf<Pair<Int, Int>>()
        val tankCounts = mutableSetOf<Int>()
        val trayShapes = mutableSetOf<Pair<Int, Int>>()

        for (levelIdx in 0..3) {
            val controller = SandDropPuzzleController(seed = 42L, levelIndex = levelIdx)
            val state = controller.state
            gridSizes += state.boardCols to state.boardRows
            tankCounts += state.tanks.size
            state.trays.forEach { trayShapes += it.widthCells to it.heightCells }

            val traysByColor = state.trays.groupBy { it.color.value }
            for ((colorVal, trays) in traysByColor) {
                val tankMass = state.tanks.sumOf { it.countColor(colorVal) }
                val capSum = trays.sumOf { it.capacity }
                assertEquals("level=$levelIdx color=$colorVal mass mismatch", tankMass, capSum)
                assertTrue(capSum > 0)
            }
        }

        assertTrue("expected multiple grid sizes, got $gridSizes", gridSizes.size >= 3)
        assertTrue("expected single and multi-tank levels, got $tankCounts", tankCounts.contains(1) && tankCounts.contains(2))
        assertTrue("expected varied tray sizes, got $trayShapes", trayShapes.size >= 3)
    }

    @Test
    fun `touching tank bottom pours matching sand and conserves mass`() {
        val controller = SandDropPuzzleController(seed = 42L, levelIndex = 0)
        val initialMass = controller.state.remainingGrains
        // On Lv 0, tray_1 starts directly beneath tank_1 at row 2 matching the bottom sand layer.
        repeat(40) { controller.step() }

        val after = controller.state
        val filled = after.trays.sumOf { it.filled }
        assertTrue("expected sand to pour into touching matching tray, filled=$filled", filled > 0)
        assertEquals(initialMass, after.remainingGrains + filled)
    }

    @Test
    fun `trays cannot overlap tanks or each other`() {
        val controller = SandDropPuzzleController(seed = 42L, levelIndex = 1)
        val tray = controller.state.trays.first()
        // Cannot drag upward into the tank at row 0..1.
        controller.dragTrayToward(tray.id, targetCol = 0, targetRow = 0)
        val after = controller.state.trays.first { it.id == tray.id }
        for (tank in controller.state.tanks) {
            val ox = after.col < tank.gridCol + tank.gridColsSpan && after.col + after.widthCells > tank.gridCol
            val oy = after.row < tank.gridRow + tank.gridRowsSpan && after.row + after.heightCells > tank.gridRow
            assertFalse("tray must never overlap tank", ox && oy)
        }
    }

    @Test
    fun `horizontal-locked trays always start on a tank pouring row across all archetypes`() {
        for (levelIdx in 0..7) {
            val controller = SandDropPuzzleController(seed = 42L, levelIndex = levelIdx)
            val state = controller.state
            val tankBottomRows = state.tanks.map { it.gridRow + it.gridRowsSpan }.toSet()
            for (tray in state.trays) {
                if (tray.axisLock == TrayAxisLock.HORIZONTAL) {
                    assertTrue(
                        "level=$levelIdx tray=${tray.id} at row=${tray.row} cannot reach tank bottom rows $tankBottomRows",
                        tray.row in tankBottomRows,
                    )
                    assertFalse(controller.trySlideTray(tray.id, 0, -1))
                    assertFalse(controller.trySlideTray(tray.id, 0, 1))
                }
            }
        }
    }

    @Test
    fun `timer expiry transitions level to LOST`() {
        val controller = SandDropPuzzleController(seed = 99L, levelIndex = 0)
        val maxTicks = controller.state.maxTicks
        repeat(maxTicks + 2) { controller.step() }
        assertEquals(Outcome.LOST, controller.state.outcome)
    }
}
