package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SandDropPuzzleControllerTest {

    @Test
    fun `initial tray capacities equal exact per-color sand mass in tank`() {
        for (levelIdx in 0..4) {
            val controller = SandDropPuzzleController(seed = 42L, levelIndex = levelIdx)
            val state = controller.state
            val colorsInTrays = state.trays.groupBy { it.color }
            for ((color, colorTrays) in colorsInTrays) {
                val expected = state.tankGrid.count(color)
                val sumCap = colorTrays.sumOf { it.capacity }
                assertEquals("level=$levelIdx color=$color mass mismatch", expected, sumCap)
                assertTrue(sumCap > 0)
            }
        }
    }

    @Test
    fun `sliding a matching tray to row 0 pours sand and conserves total mass`() {
        val controller = SandDropPuzzleController(seed = 42L, levelIndex = 0)
        val initialMass = controller.state.remainingGrains

        // Find the bottom-left sand color in the tank and slide its matching tray to (0, 0).
        val bottomLeftColor = controller.state.tankGrid.pixels[(controller.tankHeight - 1) * controller.tankWidth + 2]!!
        val matchingTray = controller.state.trays.first { it.color == bottomLeftColor }
        controller.dragTrayToward(matchingTray.id, targetCol = 0, targetRow = 0)

        val positioned = controller.state.trays.first { it.id == matchingTray.id }
        assertEquals(0, positioned.row)

        repeat(40) { controller.step() }

        val after = controller.state
        val filled = after.trays.first { it.id == matchingTray.id }.filled
        assertTrue("expected matching sand to pour into row-0 tray, filled=$filled", filled > 0)
        assertEquals(initialMass, after.remainingGrains + after.trays.sumOf { it.filled })
    }

    @Test
    fun `trays cannot overlap each other when dragged into occupied cells`() {
        val controller = SandDropPuzzleController(seed = 42L, levelIndex = 0)
        val trays = controller.state.trays
        assertTrue(trays.size >= 2)
        val a = trays[0]
        val b = trays[1]

        // Drag tray A directly onto tray B's coordinates.
        controller.dragTrayToward(a.id, b.col, b.row)
        val afterA = controller.state.trays.first { it.id == a.id }
        val afterB = controller.state.trays.first { it.id == b.id }

        val overlapX = afterA.col < afterB.col + afterB.widthCells && afterA.col + afterA.widthCells > afterB.col
        val overlapY = afterA.row < afterB.row + afterB.heightCells && afterA.row + afterA.heightCells > afterB.row
        assertFalse("trays must never overlap", overlapX && overlapY)
    }

    @Test
    fun `horizontal-locked tray refuses vertical movement`() {
        val controller = SandDropPuzzleController(seed = 7L, levelIndex = 4)
        val locked = controller.state.trays.firstOrNull { it.axisLock == TrayAxisLock.HORIZONTAL }
        if (locked != null) {
            assertFalse(controller.trySlideTray(locked.id, 0, -1))
            assertFalse(controller.trySlideTray(locked.id, 0, 1))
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
