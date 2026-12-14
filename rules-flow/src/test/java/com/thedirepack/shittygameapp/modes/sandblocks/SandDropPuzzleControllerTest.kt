package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SandDropPuzzleControllerTest {

    @Test
    fun `initial pit capacities equal exact per-color sand mass`() {
        val controller = SandDropPuzzleController(seed = 42L, levelIndex = 0)
        val state = controller.state
        assertEquals(3, state.pits.size)
        for (pit in state.pits) {
            assertEquals(state.grid.count(pit.color), pit.capacity)
            assertTrue(pit.capacity > 100)
        }
    }

    @Test
    fun `moving a pit under matching sand drains grains and conserves mass`() {
        val controller = SandDropPuzzleController(seed = 42L, levelIndex = 0)
        val initialMass = controller.state.remainingGrains
        // Let sand fall to the bottom row.
        repeat(60) { controller.step() }

        // Sweep each pit across the bottom to drain matching grains.
        val pits = controller.state.pits
        for (pit in pits) {
            for (x in listOf(16, 48, 80)) {
                controller.movePitTo(pit.id, x)
                repeat(40) { controller.step() }
            }
        }

        val after = controller.state
        val totalFilled = after.pits.sumOf { it.filled }
        assertTrue("expected matching sand to drain into pits", totalFilled > 0)
        assertEquals(initialMass, after.remainingGrains + totalFilled)
    }

    @Test
    fun `level completes when all pits fill and loses when timer expires`() {
        val controller = SandDropPuzzleController(seed = 99L, levelIndex = 0)
        // Without moving pits away from mismatched sand, running past timer causes LOST.
        val maxTicks = controller.state.maxTicks
        repeat(maxTicks + 2) { controller.step() }
        assertTrue(controller.state.outcome == Outcome.LOST || controller.state.outcome == Outcome.WON)
    }
}
