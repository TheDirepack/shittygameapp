package com.thedirepack.shittygameapp.modes.regionlogic

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionLogicGeneratorTest {

    private val generator = RegionLogicGenerator()

    @Test
    fun `generator exposes stable id and version`() {
        assertEquals("region_logic", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `generation is deterministic for the same seed and level index`() {
        val first = generator.generate(seed = 123L, levelIndex = 2)
        val second = generator.generate(seed = 123L, levelIndex = 2)
        assertEquals(first.initialState, second.initialState)
        assertEquals(first.witness, second.witness)
        assertEquals(first.gameId, second.gameId)
        assertEquals(first.rulesVersion, second.rulesVersion)
        assertEquals(first.generatorId, second.generatorId)
        assertEquals(first.generatorVersion, second.generatorVersion)
    }

    @Test
    fun `different level indices produce different puzzles`() {
        val first = generator.generate(seed = 99L, levelIndex = 0)
        val second = generator.generate(seed = 99L, levelIndex = 1)
        assertNotEquals(first.initialState.cells, second.initialState.cells)
    }

    @Test
    fun `generated level metadata matches the contract`() {
        val level = generator.generate(seed = 5L, levelIndex = 3)
        assertEquals("region_logic", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("region_logic", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(5L, level.seed)
        assertEquals(3, level.levelIndex)
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
    }

    @Test
    fun `one hundred seeds generate unique-solution puzzles`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            val cells = level.initialState.cells
            assertEquals("grid size for seed $seed", 16, cells.size)
            assertEquals("exactly one solution for seed $seed", 1,
                RegionLogicSolver.countSolutions(cells, limit = 2))
        }
    }

    @Test
    fun `clues are a subset of the solved grid and the witness completes it`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            val initial = level.initialState
            // Clues must be the non-zero cells and must be consistent.
            assertEquals(initial.cells.indices.filter { initial.cells[it] != 0 }.toSet(), initial.clues)
            assertEquals("clue cells must not conflict for seed $seed", emptySet<Int>(), initial.conflicts)

            // Replay witness through the real controller.
            val controller = RegionLogicMode().create(level, null)
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> {
                        val result = controller.dispatch(step.action)
                        assertTrue("witness action must be accepted for seed $seed: $step", result.accepted)
                    }
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertEquals("witness must win for seed $seed", Outcome.WON, controller.state.outcome)
            // Witness solution must respect every clue.
            for (index in initial.clues) {
                assertEquals(initial.cells[index], controller.state.cells[index])
            }
        }
    }

    @Test
    fun `generated witnesses only assign to previously empty non-clue cells`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            val initial = level.initialState
            for (step in level.witness) {
                require(step is GameWitnessStep.Action)
                val action = step.action as RegionLogicAction.Assign
                val index = action.row * 4 + action.col
                assertEquals("seed $seed assigns to a clue cell", 0, initial.cells[index])
                assertTrue(action.value in 1..4)
            }
        }
    }

    @Test
    fun `solver reports multiple solutions for an underconstrained board`() {
        val empty = List(16) { 0 }
        assertEquals(2, RegionLogicSolver.countSolutions(empty, limit = 2))
        // A row fully fixed still leaves many solutions.
        val oneRow = listOf(1, 2, 3, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
        assertEquals(2, RegionLogicSolver.countSolutions(oneRow, limit = 2))
    }

    @Test
    fun `solver counts exactly one solution for a solved grid and zero for a contradiction`() {
        val solved = listOf(
            1, 2, 3, 4,
            3, 4, 1, 2,
            2, 1, 4, 3,
            4, 3, 2, 1,
        )
        assertEquals(1, RegionLogicSolver.countSolutions(solved, limit = 2))
        val contradiction = listOf(
            1, 1, 0, 0,
            0, 0, 0, 0,
            0, 0, 0, 0,
            0, 0, 0, 0,
        )
        assertEquals(0, RegionLogicSolver.countSolutions(contradiction, limit = 2))
    }
}
