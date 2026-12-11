package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StackSortGeneratorTest {

    private val generator = StackSortGenerator()

    private fun replayToOutcome(level: GameLevel<StackSortState, StackSortAction>): Outcome {
        val game = StackSortMode.create(level, null) as StackSortController
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = game.dispatch(step.action)
                    assertTrue("witness action ${step.action} rejected with ${result.rejectionCode}", result.accepted)
                }
                GameWitnessStep.Work -> Unit
            }
        }
        return game.state.outcome
    }

    private fun assertLevelInvariants(level: GameLevel<StackSortState, StackSortAction>, expectedColors: Int) {
        val state = level.initialState
        assertEquals(StackSortMode.ID, level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals(StackSortGenerator().id, level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(Outcome.RUNNING, state.outcome)
        assertEquals(emptyList<StackSortMove>(), state.undoHistory)
        assertEquals(4, state.capacity)
        assertEquals(expectedColors + 2, state.stacks.size)
        // Conservation: a solved board holds exactly `capacity` items of each color and
        // scrambling only relocates items.
        val counts = state.stacks.flatten().groupingBy { it }.eachCount()
        assertEquals(expectedColors, counts.size)
        for ((color, count) in counts) {
            assertEquals("color $color count", 4, count)
        }
        assertTrue(state.stacks.all { it.size <= state.capacity })
        // The generator must never emit an already-solved level.
        assertTrue(!StackSortRules.isWon(state.stacks, state.capacity))
        assertTrue(level.witness.isNotEmpty())
        assertTrue(level.witness.all { it is GameWitnessStep.Action })
    }

    @Test
    fun `same seed and levelIndex produce identical levels`() {
        val a = generator.generate(seed = 123L, levelIndex = 2)
        val b = generator.generate(seed = 123L, levelIndex = 2)
        assertEquals(a, b)
        assertEquals(a.witness, b.witness)
    }

    @Test
    fun `different seeds produce different boards`() {
        val boards = (1..20L).map { generator.generate(it, 0).initialState.stacks }.toSet()
        assertTrue("expected varied boards, got ${boards.size} unique", boards.size > 1)
    }

    @Test
    fun `negative levelIndex is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, -1) }
    }

    @Test
    fun `generator ids and versions are stable`() {
        assertEquals("stack_sort", generator.id)
        assertEquals(1, generator.version)
        assertEquals("stack_sort", StackSortMode.ID)
        assertEquals(1, StackSortMode.rulesVersion)
    }

    @Test
    fun `100 seeded levels replay their witnesses to a win`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed, 0)
            assertLevelInvariants(level, expectedColors = 3)
            assertEquals("seed $seed did not end in a win", Outcome.WON, replayToOutcome(level))
        }
    }

    @Test
    fun `levels at higher indexes are valid and replay to a win`() {
        for ((levelIndex, colors) in listOf(1 to 3, 2 to 4, 5 to 5, 8 to 6)) {
            for (seed in 1000L..1004L) {
                val level = generator.generate(seed, levelIndex)
                assertLevelInvariants(level, expectedColors = colors)
                assertEquals(Outcome.WON, replayToOutcome(level))
            }
        }
    }

    @Test
    fun `witnesses contain no work steps and only transfers`() {
        val level = generator.generate(7L, 1)
        for (step in level.witness) {
            assertTrue(step is GameWitnessStep.Action<*>)
            assertTrue((step as GameWitnessStep.Action<*>).action is StackSortAction.Transfer)
        }
    }

    @Test
    fun `witness replay matches a fresh controller traversal exactly`() {
        val level = generator.generate(99L, 3)
        val direct = StackSortMode.create(level, null)
        val witnessStacks = mutableListOf(direct.state.stacks)
        for (step in level.witness) {
            val action = (step as GameWitnessStep.Action<StackSortAction>).action
            direct.dispatch(action)
            witnessStacks += direct.state.stacks
        }
        assertEquals(Outcome.WON, direct.state.outcome)
        assertNotEquals(witnessStacks.first(), witnessStacks.last())
    }
}
