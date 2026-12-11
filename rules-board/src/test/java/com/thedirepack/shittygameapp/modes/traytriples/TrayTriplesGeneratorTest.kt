package com.thedirepack.shittygameapp.modes.traytriples

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrayTriplesGeneratorTest {

    private val generator = TrayTriplesGenerator()
    private val mode = TrayTriplesMode()

    private fun replay(level: com.thedirepack.shittygameapp.core.GameLevel<TrayTriplesState, TrayTriplesAction>): Pair<Int, Outcome> {
        val controller = mode.create(level)
        var taps = 0
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue("witness tap rejected: ${result.rejectionCode}", result.accepted)
                    assertTrue(controller.state.tray.size <= TrayTriplesRules.TRAY_CAPACITY)
                    taps++
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        return taps to controller.state.outcome
    }

    @Test
    fun `advertised ids and versions`() {
        assertEquals("tray_triples", generator.id)
        assertEquals(1, generator.version)
        val level = generator.generate(1L, 0)
        assertEquals("tray_triples", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("tray_triples", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(0, level.levelIndex)
    }

    @Test
    fun `generation is deterministic per seed and level index`() {
        for (seed in 1L..120L) {
            assertEquals(generator.generate(seed, 0), generator.generate(seed, 0))
            assertEquals(generator.generate(seed, 3), generator.generate(seed, 3))
        }
    }

    @Test
    fun `distinct seeds and level indices produce distinct boards`() {
        val base = generator.generate(11L, 0)
        assertNotEquals(base.initialState.boardItems, generator.generate(12L, 0).initialState.boardItems)
        assertNotEquals(base.initialState.boardItems, generator.generate(11L, 1).initialState.boardItems)
    }

    @Test
    fun `level size scales with level index`() {
        assertEquals(18, generator.generate(7L, 0).initialState.boardItems.size)
        assertEquals(24, generator.generate(7L, 1).initialState.boardItems.size)
        assertEquals(30, generator.generate(7L, 2).initialState.boardItems.size)
        assertEquals(27, generator.generate(7L, 3).initialState.boardItems.size)
    }

    @Test
    fun `every category appears a multiple of three times`() {
        for (seed in 1L..120L) {
            val counts = generator.generate(seed, 1).initialState.boardItems.groupingBy { it.category }.eachCount()
            for ((category, count) in counts) {
                assertEquals("seed=$seed category=$category", 0, count % 3)
            }
        }
    }

    @Test
    fun `item ids are unique and cells and layers are consistent with exposure math`() {
        for (seed in 1L..60L) {
            val board = generator.generate(seed, 0).initialState.boardItems
            assertEquals(board.size, board.map { it.id }.distinct().size)
            // No two items share the same cell and layer.
            assertEquals(board.size, board.map { Triple(it.cellX, it.cellY, it.layer) }.distinct().size)
        }
    }

    @Test
    fun `initial state is running with an empty tray`() {
        for (seed in 1L..120L) {
            val state = generator.generate(seed, 0).initialState
            assertEquals(Outcome.RUNNING, state.outcome)
            assertTrue(state.tray.isEmpty())
        }
    }

    @Test
    fun `witness is present and consists of taps`() {
        val level = generator.generate(5L, 0)
        assertTrue(level.witness.isNotEmpty())
        assertTrue(level.witness.all { it is GameWitnessStep.Action<*> && it.action is TrayTriplesAction.Tap })
    }

    @Test
    fun `generated witness wins through the real controller for at least 100 seeds`() {
        for (seed in 1L..120L) {
            val level = generator.generate(seed, 0)
            val (taps, outcome) = replay(level)
            assertEquals("seed=$seed", Outcome.WON, outcome)
            assertEquals(level.initialState.boardItems.size, taps)
        }
    }

    @Test
    fun `generated witness wins across level indices`() {
        for (levelIndex in 0..5) {
            for (seed in 1L..25L) {
                val level = generator.generate(seed, levelIndex)
                val (_, outcome) = replay(level)
                assertEquals("levelIndex=$levelIndex seed=$seed", Outcome.WON, outcome)
            }
        }
    }

    @Test
    fun `witness replay ends with board and tray empty`() {
        for (seed in 1L..40L) {
            val level = generator.generate(seed, 2)
            val controller = mode.create(level)
            for (step in level.witness) {
                if (step is GameWitnessStep.Action) controller.dispatch(step.action)
            }
            assertTrue(controller.state.boardItems.isEmpty())
            assertTrue(controller.state.tray.isEmpty())
        }
    }
}
