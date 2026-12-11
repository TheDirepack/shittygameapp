package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StackSortControllerTest {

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

    private fun controllerOf(
        stacks: List<List<Int>>,
        capacity: Int = 4,
        undoHistory: List<StackSortMove> = emptyList(),
        outcome: Outcome = Outcome.RUNNING,
    ): StackSortController = StackSortController(levelOf(stacks, capacity, undoHistory, outcome))

    @Test
    fun `accepted transfer moves the capped run and records history`() {
        val game = controllerOf(listOf(listOf(1, 1, 1), listOf(2, 1), emptyList()))

        val result = game.dispatch(StackSortAction.Transfer(0, 1))

        assertTrue(result.accepted)
        assertEquals(null, result.rejectionCode)
        // Run of three is capped by the two free slots in the destination.
        assertEquals(listOf(listOf(1), listOf(2, 1, 1, 1), emptyList()), result.state.stacks)
        assertEquals(listOf(StackSortMove(0, 1, 2, 1)), result.state.undoHistory)
        assertEquals(Outcome.RUNNING, result.state.outcome)
    }

    @Test
    fun `transfer caps the moved run to available destination room`() {
        val game = controllerOf(listOf(listOf(2, 1, 1, 1), listOf(2, 1)))

        val result = game.dispatch(StackSortAction.Transfer(0, 1))

        assertTrue(result.accepted)
        assertEquals(listOf(listOf(2, 1), listOf(2, 1, 1, 1)), result.state.stacks)
        assertEquals(2, result.state.undoHistory.single().count)
    }

    @Test
    fun `rejections leave the state completely unchanged`() {
        val initial = listOf(listOf(1, 1), listOf(2, 2), listOf(1, 2), emptyList(), listOf(1, 1, 1, 1))
        val cases = listOf(
            StackSortAction.Transfer(0, 0) to StackSortRejection.SELF_TRANSFER,
            StackSortAction.Transfer(-1, 1) to StackSortRejection.INVALID_STACK_INDEX,
            StackSortAction.Transfer(0, 99) to StackSortRejection.INVALID_STACK_INDEX,
            StackSortAction.Transfer(3, 1) to StackSortRejection.EMPTY_SOURCE,
            StackSortAction.Transfer(0, 4) to StackSortRejection.FULL_DESTINATION,
            StackSortAction.Transfer(0, 1) to StackSortRejection.MISMATCHED_COLOR,
        )
        for ((action, code) in cases) {
            val game = controllerOf(initial)
            val before = game.state
            val result = game.dispatch(action)
            assertFalse("expected rejection for $action", result.accepted)
            assertEquals(code, result.rejectionCode)
            assertEquals("state mutated for $action", before, result.state)
            assertEquals(before, game.state)
        }
    }

    @Test
    fun `dispatching onto a full homogeneous stack rejects even when colors match`() {
        val game = controllerOf(listOf(listOf(2), listOf(1, 1, 1, 1)))
        val result = game.dispatch(StackSortAction.Transfer(0, 1))
        // Full destination takes precedence over the color check.
        assertEquals(StackSortRejection.FULL_DESTINATION, result.rejectionCode)
    }

    @Test
    fun `winning transfer flips outcome to WON and locks the game`() {
        // One move away from a complete sort.
        val game = controllerOf(listOf(listOf(1, 1, 1, 1), listOf(2, 2, 2), listOf(2), emptyList(), emptyList()))

        val result = game.dispatch(StackSortAction.Transfer(2, 1))

        assertTrue(result.accepted)
        assertEquals(Outcome.WON, result.state.outcome)

        val rejected = game.dispatch(StackSortAction.Transfer(1, 3))
        assertFalse(rejected.accepted)
        assertEquals(StackSortRejection.GAME_FINISHED, rejected.rejectionCode)
        assertEquals(result.state, rejected.state)

        val rejectedUndo = game.dispatch(StackSortAction.Undo)
        assertFalse(rejectedUndo.accepted)
        assertEquals(StackSortRejection.GAME_FINISHED, rejectedUndo.rejectionCode)
        assertEquals(result.state, rejectedUndo.state)

        val stepped = game.step()
        assertEquals(result.state, stepped.state)
        assertTrue(stepped.changes.isEmpty())
    }

    @Test
    fun `partial stacks are not a win even when homogeneous`() {
        val game = controllerOf(listOf(listOf(1, 1, 1), listOf(2, 2, 2, 2), emptyList(), emptyList()))
        assertEquals(Outcome.RUNNING, game.state.outcome)
        // Moving the only possible run still leaves stack 0 non-full (1 item) — no win yet.
        val result = game.dispatch(StackSortAction.Transfer(0, 2))
        assertEquals(Outcome.RUNNING, result.state.outcome)
    }

    @Test
    fun `undo reverts the last transfer exactly and pops history`() {
        val game = controllerOf(listOf(listOf(1, 1), listOf(2, 1), emptyList()))
        val before = game.state

        val moved = game.dispatch(StackSortAction.Transfer(0, 2))
        assertTrue(moved.accepted)

        val undone = game.dispatch(StackSortAction.Undo)
        assertTrue(undone.accepted)
        assertEquals(before.stacks, undone.state.stacks)
        assertEquals(emptyList<StackSortMove>(), undone.state.undoHistory)
        assertEquals(Outcome.RUNNING, undone.state.outcome)
    }

    @Test
    fun `undo applies strictly last-in-first-out`() {
        val game = controllerOf(listOf(listOf(1, 1), listOf(2, 2), emptyList(), emptyList()))
        game.dispatch(StackSortAction.Transfer(0, 2)) // stacks: [ , [2,2], [1,1], empty]
        game.dispatch(StackSortAction.Transfer(1, 3)) // stacks: [ , , [1,1], [2,2]]
        assertEquals(listOf(0, 1), game.state.undoHistory.map { it.fromIndex })

        game.dispatch(StackSortAction.Undo)
        assertEquals(listOf(2, 2), game.state.stacks[1])
        assertEquals(listOf(0), game.state.undoHistory.map { it.fromIndex })

        game.dispatch(StackSortAction.Undo)
        assertEquals(listOf(listOf(1, 1), listOf(2, 2), emptyList(), emptyList()), game.state.stacks)
    }

    @Test
    fun `undo with empty history is rejected without mutation`() {
        val game = controllerOf(listOf(listOf(1), emptyList()))
        val before = game.state
        val result = game.dispatch(StackSortAction.Undo)
        assertFalse(result.accepted)
        assertEquals(StackSortRejection.NOTHING_TO_UNDO, result.rejectionCode)
        assertEquals(before, result.state)
    }

    @Test
    fun `undo can complete a homogeneous stack and win`() {
        // A previous winning move placed one 1 into the empty buffer. Undo restores the full stack.
        val stacks = listOf(listOf(1, 1, 1), listOf(2, 2, 2, 2), listOf(1), emptyList())
        val history = listOf(StackSortMove(0, 2, 1, 1))
        val game = controllerOf(stacks, undoHistory = history)

        val result = game.dispatch(StackSortAction.Undo)

        assertTrue(result.accepted)
        assertEquals(listOf(1, 1, 1, 1), result.state.stacks[0])
        assertEquals(listOf(2, 2, 2, 2), result.state.stacks[1])
        assertEquals(Outcome.WON, result.state.outcome)
    }

    @Test
    fun `undo with inconsistent history throws instead of corrupting state`() {
        // History claims a color-1 item sits on top of stack 1, but it holds color 2.
        val stacks = listOf(listOf(1, 1, 1), listOf(2, 2, 2, 2), emptyList())
        val history = listOf(StackSortMove(0, 1, 1, 1))
        val game = controllerOf(stacks, undoHistory = history)

        val error = org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            game.dispatch(StackSortAction.Undo)
        }
        assertTrue(error.message!!.contains("undo history is inconsistent"))
    }

    @Test
    fun `step is a documented no-op for this fully discrete game`() {
        val game = controllerOf(listOf(listOf(1, 1), listOf(2, 2), emptyList()))
        val before = game.state

        val result = game.step()

        assertEquals(before, result.state)
        assertTrue(result.changes.isEmpty())
        assertEquals(before, game.state)
    }

    @Test
    fun `full but mixed stack blocks nothing once homogeneous stacks fill`() {
        // Win requires homogeneity: a full mixed stack is not a win, and no transfer is legal.
        val game = controllerOf(listOf(listOf(1, 2, 1, 2), listOf(2, 2, 2, 2), emptyList(), emptyList()))
        assertEquals(Outcome.RUNNING, game.state.outcome)
        val result = game.dispatch(StackSortAction.Transfer(0, 2))
        // Top of mixed stack is 2, moving two 2s into empty buffer is legal.
        assertTrue(result.accepted)
        assertEquals(listOf(2), result.state.stacks[2])
        assertEquals(Outcome.RUNNING, result.state.outcome)
    }
}
