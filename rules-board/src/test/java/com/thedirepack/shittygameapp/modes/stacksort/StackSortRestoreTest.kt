package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StackSortRestoreTest {

    private fun levelOf(
        stacks: List<List<Int>>,
        capacity: Int = 4,
        undoHistory: List<StackSortMove> = emptyList(),
        outcome: Outcome = Outcome.RUNNING,
    ): GameLevel<StackSortState, StackSortAction> = GameLevel(
        gameId = StackSortMode.ID,
        rulesVersion = 1,
        generatorId = "stack_sort",
        generatorVersion = 1,
        seed = 42,
        levelIndex = 0,
        initialState = StackSortState(stacks, capacity, undoHistory, outcome),
        witness = emptyList(),
    )

    private fun board(): List<List<Int>> =
        listOf(listOf(1, 1), listOf(2, 1), listOf(2), emptyList(), emptyList())

    @Test
    fun `restored controller reproduces the exact remaining trajectory`() {
        val level = levelOf(board())
        val original = StackSortController(level)
        original.dispatch(StackSortAction.Transfer(0, 3))
        original.dispatch(StackSortAction.Transfer(1, 3))

        val snapshot = original.state
        val restored = StackSortController(level, snapshot)
        assertEquals(snapshot, restored.state)

        val tail = listOf(
            StackSortAction.Transfer(3, 4),
            StackSortAction.Transfer(2, 4),
            StackSortAction.Undo,
            StackSortAction.Transfer(2, 4),
        )
        for (action in tail) {
            val a = original.dispatch(action)
            val b = restored.dispatch(action)
            assertEquals(a.accepted, b.accepted)
            assertEquals(a.rejectionCode, b.rejectionCode)
            assertEquals(a.state, b.state)
        }
    }

    @Test
    fun `mode create with a restored state matches direct controller restore`() {
        val level = levelOf(board())
        val original = StackSortMode.create(level, null) as StackSortController
        original.dispatch(StackSortAction.Transfer(0, 3))

        val viaMode = StackSortMode.create(level, original.state)

        assertEquals(original.state, viaMode.state)
    }

    @Test
    fun `restoring preserves a terminal outcome verbatim without re-evaluating it`() {
        val won = StackSortState(
            stacks = listOf(listOf(1, 1, 1, 1), listOf(2, 2, 2, 2), emptyList(), emptyList(), emptyList()),
            capacity = 4,
            undoHistory = listOf(StackSortMove(0, 2, 4, 1)),
            outcome = Outcome.WON,
        )
        val level = levelOf(won.stacks, outcome = Outcome.RUNNING)
        val restored = StackSortController(level, won)

        assertEquals(Outcome.WON, restored.state.outcome)
        assertEquals(won, restored.state)

        val rejected = restored.dispatch(StackSortAction.Transfer(0, 2))
        assertTrue(!rejected.accepted)
        assertEquals("GAME_FINISHED", rejected.rejectionCode)
        assertEquals(won, rejected.state)
    }

    @Test
    fun `restoring rejects a stack count mismatch`() {
        val level = levelOf(board())
        val foreign = StackSortState(listOf(listOf(1), emptyList()), 4, emptyList(), Outcome.RUNNING)
        assertThrows(IllegalArgumentException::class.java) {
            StackSortController(level, foreign)
        }
    }

    @Test
    fun `restoring rejects a capacity mismatch`() {
        val level = levelOf(board())
        val wrongCapacity = StackSortState(board(), 5, emptyList(), Outcome.RUNNING)
        assertThrows(IllegalArgumentException::class.java) {
            StackSortController(level, wrongCapacity)
        }
    }

    @Test
    fun `undo history survives a restore round trip`() {
        val level = levelOf(board())
        val game = StackSortController(level)
        game.dispatch(StackSortAction.Transfer(0, 3))
        game.dispatch(StackSortAction.Transfer(1, 3))

        val restored = StackSortController(level, game.state)
        assertEquals(game.state.undoHistory, restored.state.undoHistory)

        restored.dispatch(StackSortAction.Undo)
        restored.dispatch(StackSortAction.Undo)
        assertEquals(board(), restored.state.stacks)
        assertEquals(emptyList<StackSortMove>(), restored.state.undoHistory)
    }

    @Test
    fun `restored mid-win-sequence can still finish the game`() {
        // One transfer away from a full sort: restore, play it, expect WON.
        val almostWon = listOf(listOf(1, 1, 1, 1), listOf(2, 2, 2), listOf(2), emptyList(), emptyList())
        val level = levelOf(almostWon)
        val snapshot = StackSortState(almostWon, 4, listOf(StackSortMove(2, 4, 1, 2)), Outcome.RUNNING)

        val restored = StackSortController(level, snapshot)
        val result = restored.dispatch(StackSortAction.Transfer(2, 1))

        assertTrue(result.accepted)
        assertEquals(Outcome.WON, result.state.outcome)
    }
}
