package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrowEscapeRestoreTest {

    private fun arrow(id: String, direction: ArrowEscapeDirection, vararg cells: GridPosition) =
        ArrowEscapeArrow.of(id, direction, cells.toList())

    private fun level(initial: ArrowEscapeState): GameLevel<ArrowEscapeState, ArrowEscapeAction> =
        GameLevel(
            gameId = ArrowEscapeMode.ID,
            rulesVersion = 1,
            generatorId = ArrowEscapeMode.ID,
            generatorVersion = 1,
            seed = 42L,
            levelIndex = 0,
            initialState = initial,
            witness = emptyList(),
        )

    @Test
    fun `restore preserves an in-progress game exactly`() {
        val arrows = listOf(
            arrow("a", ArrowEscapeDirection.UP, GridPosition(0, 0)),
            arrow("b", ArrowEscapeDirection.UP, GridPosition(0, 2)),
            arrow("c", ArrowEscapeDirection.UP, GridPosition(3, 4)),
        )
        val first = ArrowEscapeMode.create(level(ArrowEscapeState(6, 6, arrows)), null)
        val played = first.dispatch(ArrowEscapeAction.Tap("b"))
        assertTrue(played.accepted)
        val midState = first.state

        val restored = ArrowEscapeMode.create(level(ArrowEscapeState(6, 6, arrows)), midState)
        assertSame(midState, restored.state)
        assertEquals(listOf("b"), restored.state.removals)

        val next = restored.dispatch(ArrowEscapeAction.Tap("a"))
        assertTrue(next.accepted)
        assertEquals(listOf("b", "a"), next.state.removals)
        val last = restored.dispatch(ArrowEscapeAction.Tap("c"))
        assertTrue(last.accepted)
        assertEquals(Outcome.WON, last.state.outcome)
        assertEquals(listOf("b", "a", "c"), last.state.removals)
    }

    @Test
    fun `restore preserves a terminal outcome verbatim without recomputing it`() {
        val arrows = listOf(arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)))
        val restored = ArrowEscapeState(6, 6, arrows, outcome = Outcome.WON)
        val controller = ArrowEscapeMode.create(level(restored.copy(outcome = Outcome.RUNNING)), restored)
        assertSame(restored, controller.state)
        assertEquals(Outcome.WON, controller.state.outcome)
        val result = controller.dispatch(ArrowEscapeAction.Tap("a"))
        assertEquals(false, result.accepted)
        assertEquals("GAME_FINISHED", result.rejectionCode)
        assertSame(restored, result.state)
    }

    @Test
    fun `restore keeps buffered pending changes until they are drained`() {
        val arrows = listOf(
            arrow("a", ArrowEscapeDirection.UP, GridPosition(0, 0)),
            arrow("b", ArrowEscapeDirection.UP, GridPosition(0, 2)),
        )
        val first = ArrowEscapeMode.create(level(ArrowEscapeState(6, 6, arrows)), null)
        assertTrue(first.dispatch(ArrowEscapeAction.Tap("a")).accepted)
        val buffered = first.state
        assertEquals(1, buffered.pendingChanges.size)

        val restored = ArrowEscapeMode.create(level(ArrowEscapeState(6, 6, arrows)), buffered)
        assertSame(buffered, restored.state)
        val drained = restored.step()
        assertEquals(
            listOf<ArrowEscapeChange>(ArrowEscapeChange.Removed("a", ArrowEscapeDirection.UP)),
            drained.changes,
        )
        assertEquals(emptyList<ArrowEscapeChange>(), restored.state.pendingChanges)
    }

    @Test
    fun `restoring after regenerating the level finishes the remaining witness`() {
        val generator = ArrowEscapeGenerator()
        val level = generator.generate(seed = 11L, levelIndex = 0)
        val firstWitness = level.witness.filterIsInstance<GameWitnessStep.Action<ArrowEscapeAction>>().first()
        val original = ArrowEscapeMode.create(level, null)
        val tap = firstWitness.action as ArrowEscapeAction.Tap
        assertTrue(original.dispatch(tap).accepted)
        val midState = original.state

        val restored = ArrowEscapeMode.create(level, midState)
        for (step in level.witness.drop(1)) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = restored.dispatch(step.action)
                    assertTrue("witness action must be accepted after restore: $step", result.accepted)
                }
                GameWitnessStep.Work -> restored.step()
            }
        }
        assertEquals(Outcome.WON, restored.state.outcome)
    }

    @Test
    fun `restore rejects a state with mismatched board dimensions`() {
        val level = level(ArrowEscapeState(6, 6, emptyList()))
        val mismatched = ArrowEscapeState(5, 5, emptyList())
        try {
            ArrowEscapeMode.create(level, mismatched)
            org.junit.Assert.fail("mismatched restored dimensions must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
    }
}
