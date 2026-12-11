package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrowEscapeControllerTest {

    private fun arrow(id: String, direction: ArrowEscapeDirection, vararg cells: GridPosition) =
        ArrowEscapeArrow.of(id, direction, cells.toList())

    private fun state(
        vararg arrows: ArrowEscapeArrow,
        width: Int = 6,
        height: Int = 6,
        removals: List<String> = emptyList(),
        pendingChanges: List<ArrowEscapeChange> = emptyList(),
        outcome: Outcome = Outcome.RUNNING,
    ) = ArrowEscapeState(
        width = width,
        height = height,
        arrows = arrows.toList(),
        removals = removals,
        pendingChanges = pendingChanges,
        outcome = outcome,
    )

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

    private fun controller(
        vararg arrows: ArrowEscapeArrow,
        width: Int = 6,
        height: Int = 6,
    ): GameController<ArrowEscapeState, ArrowEscapeAction, ArrowEscapeChange> =
        ArrowEscapeMode.create(level(state(*arrows, width = width, height = height)), null)

    @Test
    fun `tapping the only arrow removes it and wins`() {
        val controller = controller(arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)))
        val result = controller.dispatch(ArrowEscapeAction.Tap("a"))
        assertTrue(result.accepted)
        assertTrue(result.state.arrows.isEmpty())
        assertEquals(Outcome.WON, result.state.outcome)
        assertEquals(listOf("a"), result.state.removals)
        assertEquals(
            listOf<ArrowEscapeChange>(
                ArrowEscapeChange.Removed("a", ArrowEscapeDirection.UP),
                ArrowEscapeChange.OutcomeChanged(Outcome.RUNNING, Outcome.WON),
            ),
            result.state.pendingChanges,
        )
    }

    @Test
    fun `a blocked sweep is rejected atomically and exposure arrives after the blocker leaves`() {
        val controller = controller(
            arrow("target", ArrowEscapeDirection.UP, GridPosition(3, 3)),
            arrow("blocker", ArrowEscapeDirection.UP, GridPosition(1, 3)),
        )
        val before = controller.state
        val blocked = controller.dispatch(ArrowEscapeAction.Tap("target"))
        assertEquals(false, blocked.accepted)
        assertEquals("SWEEP_BLOCKED", blocked.rejectionCode)
        assertSame(before, blocked.state)
        assertEquals(2, blocked.state.arrows.size)
        assertEquals(Outcome.RUNNING, blocked.state.outcome)

        val clearBlocker = controller.dispatch(ArrowEscapeAction.Tap("blocker"))
        assertTrue(clearBlocker.accepted)
        assertEquals(Outcome.RUNNING, clearBlocker.state.outcome)

        val exposed = controller.dispatch(ArrowEscapeAction.Tap("target"))
        assertTrue(exposed.accepted)
        assertTrue(exposed.state.arrows.isEmpty())
        assertEquals(Outcome.WON, exposed.state.outcome)
        assertEquals(listOf("blocker", "target"), exposed.state.removals)
    }

    @Test
    fun `mutual blockers reject both taps without mutation`() {
        val controller = controller(
            arrow("x", ArrowEscapeDirection.RIGHT, GridPosition(2, 2)),
            arrow("y", ArrowEscapeDirection.LEFT, GridPosition(2, 4)),
        )
        val before = controller.state
        val tapX = controller.dispatch(ArrowEscapeAction.Tap("x"))
        assertEquals(false, tapX.accepted)
        assertEquals("SWEEP_BLOCKED", tapX.rejectionCode)
        assertSame(before, tapX.state)
        val tapY = controller.dispatch(ArrowEscapeAction.Tap("y"))
        assertEquals(false, tapY.accepted)
        assertEquals("SWEEP_BLOCKED", tapY.rejectionCode)
        assertSame(before, tapY.state)
        assertEquals(Outcome.RUNNING, controller.state.outcome)
    }

    @Test
    fun `long footprints sweep every cell of their band`() {
        val controller = controller(
            arrow(
                "bar",
                ArrowEscapeDirection.UP,
                GridPosition(2, 2),
                GridPosition(2, 3),
                GridPosition(2, 4),
            ),
            arrow("blocker", ArrowEscapeDirection.UP, GridPosition(1, 4)),
        )
        val blocked = controller.dispatch(ArrowEscapeAction.Tap("bar"))
        assertEquals(false, blocked.accepted)
        assertEquals("SWEEP_BLOCKED", blocked.rejectionCode)
        val clearBlocker = controller.dispatch(ArrowEscapeAction.Tap("blocker"))
        assertTrue(clearBlocker.accepted)
        val exposed = controller.dispatch(ArrowEscapeAction.Tap("bar"))
        assertTrue(exposed.accepted)
        assertEquals(Outcome.WON, exposed.state.outcome)
    }

    @Test
    fun `a vertical long footprint sweeps its single column`() {
        val controller = controller(
            arrow(
                "pole",
                ArrowEscapeDirection.UP,
                GridPosition(2, 2),
                GridPosition(3, 2),
                GridPosition(4, 2),
            ),
            arrow("cap", ArrowEscapeDirection.UP, GridPosition(0, 2)),
        )
        val blocked = controller.dispatch(ArrowEscapeAction.Tap("pole"))
        assertEquals(false, blocked.accepted)
        assertEquals("SWEEP_BLOCKED", blocked.rejectionCode)
        val clearCap = controller.dispatch(ArrowEscapeAction.Tap("cap"))
        assertTrue(clearCap.accepted)
        val exposed = controller.dispatch(ArrowEscapeAction.Tap("pole"))
        assertTrue(exposed.accepted)
        assertEquals(Outcome.WON, exposed.state.outcome)
    }

    @Test
    fun `arrows at the boundary edge sweep nothing and are always removable`() {
        val controller = controller(
            arrow("top", ArrowEscapeDirection.UP, GridPosition(0, 3)),
            arrow("bottom", ArrowEscapeDirection.DOWN, GridPosition(5, 2)),
            arrow("middle", ArrowEscapeDirection.RIGHT, GridPosition(3, 1)),
        )
        val first = controller.dispatch(ArrowEscapeAction.Tap("top"))
        assertTrue(first.accepted)
        val second = controller.dispatch(ArrowEscapeAction.Tap("bottom"))
        assertTrue(second.accepted)
        assertEquals(Outcome.RUNNING, second.state.outcome)
        val last = controller.dispatch(ArrowEscapeAction.Tap("middle"))
        assertTrue(last.accepted)
        assertEquals(Outcome.WON, last.state.outcome)
    }

    @Test
    fun `unknown and already-removed arrows are rejected without mutation`() {
        val controller = controller(arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)))
        val before = controller.state
        val unknown = controller.dispatch(ArrowEscapeAction.Tap("nope"))
        assertEquals(false, unknown.accepted)
        assertEquals("ARROW_NOT_FOUND", unknown.rejectionCode)
        assertSame(before, unknown.state)
        val blank = controller.dispatch(ArrowEscapeAction.Tap(""))
        assertEquals(false, blank.accepted)
        assertEquals("ARROW_NOT_FOUND", blank.rejectionCode)
        assertSame(before, blank.state)
        val removed = controller.dispatch(ArrowEscapeAction.Tap("a"))
        assertTrue(removed.accepted)
        val again = controller.dispatch(ArrowEscapeAction.Tap("a"))
        assertEquals(false, again.accepted)
        assertEquals("GAME_FINISHED", again.rejectionCode)
        assertSame(removed.state, again.state)
    }

    @Test
    fun `terminal states reject new taps without mutation`() {
        val won = state(arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)), outcome = Outcome.WON)
        val controller = ArrowEscapeMode.create(level(won.copy(outcome = Outcome.RUNNING)), won)
        val before = controller.state
        val result = controller.dispatch(ArrowEscapeAction.Tap("a"))
        assertEquals(false, result.accepted)
        assertEquals("GAME_FINISHED", result.rejectionCode)
        assertSame(before, result.state)

        val lost = state(arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)), outcome = Outcome.LOST)
        val lostController = ArrowEscapeMode.create(level(lost.copy(outcome = Outcome.RUNNING)), lost)
        val lostResult = lostController.dispatch(ArrowEscapeAction.Tap("a"))
        assertEquals(false, lostResult.accepted)
        assertEquals("GAME_FINISHED", lostResult.rejectionCode)
        assertSame(lostController.state, lostResult.state)
    }

    @Test
    fun `step drains buffered changes in stable order and is a no-op afterwards`() {
        val controller = controller(
            arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)),
            arrow("c", ArrowEscapeDirection.UP, GridPosition(0, 0)),
        )
        val first = controller.dispatch(ArrowEscapeAction.Tap("a"))
        assertTrue(first.accepted)
        assertEquals(
            listOf<ArrowEscapeChange>(ArrowEscapeChange.Removed("a", ArrowEscapeDirection.UP)),
            first.state.pendingChanges,
        )
        val second = controller.dispatch(ArrowEscapeAction.Tap("c"))
        assertTrue(second.accepted)
        assertEquals(
            listOf<ArrowEscapeChange>(
                ArrowEscapeChange.Removed("a", ArrowEscapeDirection.UP),
                ArrowEscapeChange.Removed("c", ArrowEscapeDirection.UP),
                ArrowEscapeChange.OutcomeChanged(Outcome.RUNNING, Outcome.WON),
            ),
            second.state.pendingChanges,
        )
        val drained = controller.step()
        assertEquals(
            listOf<ArrowEscapeChange>(
                ArrowEscapeChange.Removed("a", ArrowEscapeDirection.UP),
                ArrowEscapeChange.Removed("c", ArrowEscapeDirection.UP),
                ArrowEscapeChange.OutcomeChanged(Outcome.RUNNING, Outcome.WON),
            ),
            drained.changes,
        )
        assertEquals(emptyList<ArrowEscapeChange>(), drained.state.pendingChanges)
        val noop = controller.step()
        assertEquals(emptyList<ArrowEscapeChange>(), noop.changes)
        assertSame(controller.state, noop.state)
    }

    @Test
    fun `step with nothing buffered is a documented no-op`() {
        val controller = controller(arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)))
        val before = controller.state
        val result = controller.step()
        assertEquals(emptyList<ArrowEscapeChange>(), result.changes)
        assertSame(before, result.state)
    }

    @Test
    fun `state invariants fail fast`() {
        val duplicated = listOf(
            arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)),
            arrow("a", ArrowEscapeDirection.UP, GridPosition(0, 0)),
        )
        try {
            ArrowEscapeState(6, 6, duplicated)
            org.junit.Assert.fail("duplicate ids must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
        val overlapping = listOf(
            arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3)),
            arrow("b", ArrowEscapeDirection.DOWN, GridPosition(3, 3)),
        )
        try {
            ArrowEscapeState(6, 6, overlapping)
            org.junit.Assert.fail("overlapping arrows must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
        try {
            ArrowEscapeState(6, 6, listOf(arrow("a", ArrowEscapeDirection.UP, GridPosition(6, 0))))
            org.junit.Assert.fail("out-of-bounds cells must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
        try {
            ArrowEscapeState(6, 6, listOf(arrow("a", ArrowEscapeDirection.UP, GridPosition(3, 3))), removals = listOf("a"))
            org.junit.Assert.fail("a removed arrow must not remain on the board")
        } catch (expected: IllegalArgumentException) {
        }
        try {
            ArrowEscapeState(6, 6, emptyList(), removals = listOf("a", "a"))
            org.junit.Assert.fail("duplicate removals must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
        try {
            ArrowEscapeState(0, 6, emptyList())
            org.junit.Assert.fail("degenerate boards must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
    }
}
