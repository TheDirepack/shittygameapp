package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeDropGeneratorTest {

    private val generator = MergeDropGenerator()

    @Test
    fun `generator exposes stable id and version`() {
        assertEquals("merge_drop", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `generation is deterministic for the same seed and level index`() {
        val first = generator.generate(seed = 123L, levelIndex = 2)
        val second = generator.generate(seed = 123L, levelIndex = 2)
        assertEquals(first, second)
    }

    @Test
    fun `different level indices produce different boards`() {
        val boards = (0..2).map { index -> generator.generate(seed = 99L, levelIndex = index).initialState.board }
        assertNotEquals(boards[0], boards[1])
        assertNotEquals(boards[1], boards[2])
        assertNotEquals(boards[0], boards[2])
    }

    @Test
    fun `different seeds produce different boards`() {
        val first = generator.generate(seed = 1L, levelIndex = 0)
        val second = generator.generate(seed = 2L, levelIndex = 0)
        assertNotEquals(first.initialState.board, second.initialState.board)
    }

    @Test
    fun `generated level metadata matches the contract`() {
        val level = generator.generate(seed = 5L, levelIndex = 3)
        assertEquals("merge_drop", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("merge_drop", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(5L, level.seed)
        assertEquals(3, level.levelIndex)
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
    }

    @Test
    fun `one hundred seeds start from two spawned tiles in a clean state`() {
        for (seed in 1..100L) {
            val initial = generator.generate(seed = seed, levelIndex = 0).initialState
            assertEquals("4x4 board for seed $seed", 16, initial.board.width * initial.board.height)
            assertEquals("two initial tiles for seed $seed", 2, initial.board.items.size)
            assertEquals(setOf("t1", "t2"), initial.board.items.map { it.id }.toSet())
            assertTrue(
                "initial tiles must be tier 2 or 4 for seed $seed",
                initial.board.items.all { it.value == 2 || it.value == 4 },
            )
            assertEquals(
                "initial tiles must sit on distinct cells for seed $seed",
                2,
                initial.board.items.map { it.cells.single() }.distinct().size,
            )
            assertEquals(0L, initial.score)
            assertEquals(3L, initial.nextItemId)
            assertNull(initial.undo)
            assertEquals(Outcome.RUNNING, initial.outcome)
        }
    }

    @Test
    fun `one hundred seeds replay their witness through the real controller`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            assertTrue("witness must be non-empty for seed $seed", level.witness.isNotEmpty())
            assertTrue("witness must be bounded for seed $seed", level.witness.size <= 12)

            val controller = MergeDropMode().create(level, null)
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> {
                        assertTrue(
                            "witness actions must be slides for seed $seed",
                            step.action is MergeDropAction.Slide,
                        )
                        val result = controller.dispatch(step.action)
                        assertTrue("witness action must be accepted for seed $seed: $step", result.accepted)
                    }
                    GameWitnessStep.Work -> controller.step()
                }
            }
            assertTrue(
                "endless mode never wins for seed $seed",
                controller.state.outcome != Outcome.WON,
            )

            // Replaying the recorded witness from a fresh controller is deterministic.
            val replay = MergeDropMode().create(level, null)
            for (step in level.witness) {
                val action = (step as GameWitnessStep.Action).action
                replay.dispatch(action)
            }
            assertEquals("witness replay must be deterministic for seed $seed", controller.state, replay.state)
        }
    }

    @Test
    fun `witness actions change the board every time`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            val controller = MergeDropMode().create(level, null)
            for (step in level.witness) {
                val before = controller.state.board
                val action = (step as GameWitnessStep.Action).action as MergeDropAction.Slide
                val result = controller.dispatch(action)
                assertTrue(result.accepted)
                assertNotEquals("slide must change the board for seed $seed", before, result.state.board)
            }
        }
    }
}
