package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StackSortChallengeGeneratorTest {

    private val generator = StackSortChallengeGenerator()

    private companion object {
        const val GENERATOR_ID = "stack_sort_challenge"
        val LEVEL_INDEXES = listOf(0, 1, 2, 4, 6, 8, 12)
        val SEEDS = 1L..32L

        /** Built once for the whole test class; 32 seeds x 7 level indexes. */
        val LEVELS: List<Pair<Int, GameLevel<StackSortState, StackSortAction>>> by lazy {
            val challenge = StackSortChallengeGenerator()
            LEVEL_INDEXES.flatMap { levelIndex ->
                SEEDS.map { seed -> levelIndex to challenge.generate(seed, levelIndex) }
            }
        }

        fun expectedColors(levelIndex: Int): Int = when (levelIndex) {
            0 -> 4
            1 -> 5
            in 2..3 -> 6
            in 4..5 -> 7
            in 6..7 -> 8
            else -> 9
        }

        fun colorTransitions(stacks: List<List<Int>>): Int =
            stacks.sumOf { stack -> stack.zipWithNext().count { (below, above) -> below != above } }
    }

    private fun replayToOutcome(level: GameLevel<StackSortState, StackSortAction>): Outcome {
        val game = StackSortMode.create(level, null)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = game.dispatch(step.action)
                    assertTrue(
                        "witness action ${step.action} rejected with ${result.rejectionCode}",
                        result.accepted,
                    )
                }
                GameWitnessStep.Work -> Unit
            }
        }
        return game.state.outcome
    }

    @Test
    fun `challenge ids and versions are stable`() {
        assertEquals(GENERATOR_ID, generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `same seed and levelIndex produce identical challenge levels`() {
        val a = generator.generate(seed = 123L, levelIndex = 5)
        val b = generator.generate(seed = 123L, levelIndex = 5)
        assertEquals(a, b)
        assertEquals(a.witness, b.witness)
    }

    @Test
    fun `color count scales from 4 to 9 across level indexes`() {
        for ((levelIndex, level) in LEVELS) {
            val state = level.initialState
            val expected = expectedColors(levelIndex)
            assertEquals("levelIndex $levelIndex stack count", expected + 2, state.stacks.size)
            assertEquals("levelIndex $levelIndex capacity", 4, state.capacity)
            val counts = state.stacks.flatten().groupingBy { it }.eachCount()
            assertEquals("levelIndex $levelIndex color count", expected, counts.size)
            for ((color, count) in counts) {
                assertEquals("levelIndex $levelIndex color $color count", 4, count)
            }
        }
    }

    @Test
    fun `no challenge level starts with a solved stack`() {
        for ((levelIndex, level) in LEVELS) {
            val state = level.initialState
            val solved = state.stacks.count { StackSortRules.isComplete(it, state.capacity) }
            assertEquals("levelIndex $levelIndex seed ${level.seed} solved stacks", 0, solved)
            assertTrue("levelIndex $levelIndex is already won", !StackSortRules.isWon(state.stacks, state.capacity))
        }
    }

    @Test
    fun `challenge boards have non-trivial adjacent color mixing`() {
        for ((levelIndex, level) in LEVELS) {
            val transitions = colorTransitions(level.initialState.stacks)
            assertTrue(
                "levelIndex $levelIndex seed ${level.seed} has $transitions transitions",
                transitions > 0,
            )
        }
    }

    @Test
    fun `challenge witnesses replay to a win across seeds and level indexes`() {
        for ((levelIndex, level) in LEVELS) {
            assertEquals(GENERATOR_ID, level.generatorId)
            assertEquals(1, level.generatorVersion)
            assertEquals(Outcome.RUNNING, level.initialState.outcome)
            assertEquals(emptyList<StackSortMove>(), level.initialState.undoHistory)
            assertTrue(level.witness.isNotEmpty())
            assertTrue(level.witness.all { it is GameWitnessStep.Action })
            assertTrue(
                "levelIndex $levelIndex witness is too short: ${level.witness.size}",
                level.witness.size >= expectedColors(levelIndex) * 2,
            )
            assertEquals(
                "levelIndex $levelIndex seed ${level.seed} did not end in a win",
                Outcome.WON,
                replayToOutcome(level),
            )
        }
    }
}
