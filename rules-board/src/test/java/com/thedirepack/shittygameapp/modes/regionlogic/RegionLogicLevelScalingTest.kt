package com.thedirepack.shittygameapp.modes.regionlogic

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Level-scaled clue removal: early levels stay nearly complete, later levels ask for
 * more cells, and every level stays uniquely solvable with a replayable witness.
 */
class RegionLogicLevelScalingTest {

    private val generator = RegionLogicGenerator()

    @Test
    fun `empty cell count grows with the level index`() {
        for (seed in 0L until 12L) {
            var previous = -1
            for (levelIndex in 0..12) {
                val empty = generator.generate(seed, levelIndex).initialState.cells.count { it == 0 }
                assertTrue("level $levelIndex seed $seed keeps at least one clue", empty < REGION_LOGIC_CELLS)
                assertTrue(
                    "empty count must not fall as levels rise (seed=$seed lv=$levelIndex: $empty after $previous)",
                    empty >= previous,
                )
                previous = empty
            }
        }
    }

    @Test
    fun `level zero asks for at most the minimum removal budget`() {
        for (seed in 0L until 12L) {
            val empty = generator.generate(seed, 0).initialState.cells.count { it == 0 }
            assertTrue("level 0 stays easy (empty=$empty)", empty <= RegionLogicGenerator.MIN_REMOVALS)
        }
    }

    @Test
    fun `later levels ask strictly more than level zero for some seed`() {
        var strictlyDeeper = false
        for (seed in 0L until 12L) {
            val early = generator.generate(seed, 0).initialState.cells.count { it == 0 }
            val late = generator.generate(seed, 10).initialState.cells.count { it == 0 }
            if (late > early) strictlyDeeper = true
            assertTrue("the board is never over-removed", late + early > 0)
        }
        assertTrue("at least one seed shows a strictly deeper late level", strictlyDeeper)
    }

    @Test
    fun `every level is uniquely solvable and its witness wins`() {
        val mode = RegionLogicMode()
        for (seed in listOf(3L, 11L, -5L)) {
            for (levelIndex in 0..10) {
                val level = generator.generate(seed, levelIndex)
                val puzzle = level.initialState.cells
                assertTrue(
                    "unique solution preserved",
                    RegionLogicSolver.countSolutions(puzzle, limit = 2) == 1,
                )
                val controller = mode.create(level)
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action ->
                            assertTrue("witness rejected at lv=$levelIndex", controller.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> controller.step()
                    }
                }
                assertEquals(Outcome.WON, controller.state.outcome)
                assertTrue(controller.state.conflicts.isEmpty())
            }
        }
    }

    @Test
    fun `generation stays deterministic per seed and level`() {
        val first = generator.generate(77L, 6)
        val second = generator.generate(77L, 6)
        assertEquals(first.initialState, second.initialState)
        assertEquals(first.witness, second.witness)
        assertNotEquals(first.initialState.cells, generator.generate(77L, 0).initialState.cells)
    }
}