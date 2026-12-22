package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Controller-level tests for sand_pits: the receiver rail (slides, bounds, overlap, ordering),
 * rejection precedence and atomicity, terminal boundaries, and restore semantics.
 *
 * Fixtures keep a sealed grain in the field so a slide never drains the puzzle into a terminal
 * outcome between two dispatches of the same test.
 */
class SandPitsControllerTest {

    /** One sealed grain in a width-3 field; capacity matches the grain mass so the state is RUNNING. */
    private fun sealedSingle(
        column: Int = 0,
        color: Int = 1,
        capacity: Int = 1,
        mouthWidth: Int = 1,
    ): SandPitsState = testState(
        rows = listOf(
            "#1#",
            "###",
        ),
        receivers = listOf(receiver("a", color, column, mouthWidth, capacity)),
    )

    private fun controller(state: SandPitsState): SandPitsController =
        SandPitsMode().create(testLevel(state)) as SandPitsController

    private fun slide(
        controller: SandPitsController,
        id: String,
        direction: SlideDirection,
    ) = controller.dispatch(SandPitsAction.MoveReceiver(id, direction))

    @Test
    fun `mode exposes stable identity and rules version`() {
        val mode = SandPitsMode()
        assertEquals("sand_pits", mode.id)
        assertEquals(1, mode.rulesVersion)
    }

    @Test
    fun `slide moves the receiver exactly one column and never moves grains`() {
        val state = sealedSingle()
        val game = controller(state)
        val before = game.state

        val right = slide(game, "a", SlideDirection.RIGHT)
        assertTrue(right.accepted)
        assertEquals(1, right.state.receivers.single().column)
        // Dispatch must never touch the field.
        assertEquals(before.cells, right.state.cells)
        assertEquals(before.grainsReceived, right.state.grainsReceived)
        assertEquals(before.grainsLost, right.state.grainsLost)

        val left = slide(game, "a", SlideDirection.LEFT)
        assertTrue(left.accepted)
        assertEquals(0, left.state.receivers.single().column)
        assertEquals(before.cells, left.state.cells)
        assertEquals(Outcome.RUNNING, left.state.outcome)
    }

    @Test
    fun `slide preserves the ordered-by-column invariant and the disjoint mouths`() {
        // Receivers can never swap order: the overlap check forbids passing through a neighbour.
        val state = testState(
            rows = listOf(
                "#1#1",
                "####",
            ),
            receivers = listOf(
                receiver("a", 1, 0, mouthWidth = 1, capacity = 1),
                receiver("b", 1, 3, mouthWidth = 1, capacity = 1),
            ),
        )
        val game = controller(state)
        val before = game.state
        assertEquals(listOf("a", "b"), before.receivers.map { it.id })

        val moved = slide(game, "a", SlideDirection.RIGHT)
        assertTrue(moved.accepted)
        assertEquals(1, moved.state.receivers.single { it.id == "a" }.column)
        assertEquals(
            "the receiver list stays ordered by column",
            moved.state.receivers.map { it.column }.sorted(),
            moved.state.receivers.map { it.column },
        )
        for (i in 0 until moved.state.receivers.lastIndex) {
            val left = moved.state.receivers[i]
            val right = moved.state.receivers[i + 1]
            assertTrue("mouths must stay disjoint", left.mouthEnd <= right.mouthStart)
        }
        // A is still left of B, so the order is unchanged.
        assertEquals(listOf("a", "b"), moved.state.receivers.map { it.id })
        // The neighbour approaches to a touching gap but can never pass through A.
        val approach = slide(game, "b", SlideDirection.LEFT)
        assertTrue(approach.accepted)
        assertEquals(2, approach.state.receivers.single { it.id == "b" }.column)
        assertEquals("MOVE_BLOCKED", slide(game, "b", SlideDirection.LEFT).rejectionCode)
        assertEquals(Outcome.RUNNING, game.state.outcome)
    }

    @Test
    fun `unknown receiver is rejected without mutation`() {
        val game = controller(sealedSingle())
        val before = game.state
        val result = slide(game, "ghost", SlideDirection.LEFT)
        assertEquals(false, result.accepted)
        assertEquals("UNKNOWN_RECEIVER", result.rejectionCode)
        assertSame(before, result.state)
        assertSame(before, game.state)
    }

    @Test
    fun `sliding past either rail boundary is rejected without mutation`() {
        val game = controller(sealedSingle())
        val before = game.state

        val offLeft = slide(game, "a", SlideDirection.LEFT)
        assertEquals(false, offLeft.accepted)
        assertEquals("MOVE_OUT_OF_BOUNDS", offLeft.rejectionCode)
        assertSame(before, offLeft.state)

        val first = slide(game, "a", SlideDirection.RIGHT)
        assertTrue(first.accepted)
        val second = slide(game, "a", SlideDirection.RIGHT)
        assertTrue(second.accepted)
        assertEquals(2, second.state.receivers.single().column)
        // Column 2 is the last cell of a width-3 field; a width-1 mouth may not go further.
        val third = slide(game, "a", SlideDirection.RIGHT)
        assertEquals(false, third.accepted)
        assertEquals("MOVE_OUT_OF_BOUNDS", third.rejectionCode)
        assertSame(second.state, third.state)
        assertSame(second.state, game.state)
    }

    @Test
    fun `a wide mouth is bounded by its own width not by its left column`() {
        val state = testState(
            rows = listOf(
                "#1.#",
                "####",
            ),
            receivers = listOf(receiver("a", 1, 0, mouthWidth = 3, capacity = 1)),
        )
        val game = controller(state)
        val one = slide(game, "a", SlideDirection.RIGHT)
        assertTrue(one.accepted)
        assertEquals(1, one.state.receivers.single().column)
        // Column 1 already spans [1,4): column 2 would reach past the width-4 field.
        val two = slide(game, "a", SlideDirection.RIGHT)
        assertEquals(false, two.accepted)
        assertEquals("MOVE_OUT_OF_BOUNDS", two.rejectionCode)
        assertEquals(1, two.state.receivers.single().column)
    }

    @Test
    fun `sliding into another receiver is rejected with MOVE_BLOCKED`() {
        val state = testState(
            rows = listOf(
                "#1.#",
                "####",
            ),
            receivers = listOf(
                receiver("a", 1, 0, mouthWidth = 1, capacity = 1),
                receiver("b", 1, 1, mouthWidth = 1, capacity = 1),
            ),
        )
        val game = controller(state)
        val before = game.state
        val blocked = slide(game, "a", SlideDirection.RIGHT)
        assertEquals(false, blocked.accepted)
        assertEquals("MOVE_BLOCKED", blocked.rejectionCode)
        assertSame(before, blocked.state)
        assertSame(before, game.state)
    }

    @Test
    fun `adjacent but non-overlapping mouths may slide up to each other`() {
        val state = testState(
            rows = listOf(
                "#1#1",
                "####",
            ),
            receivers = listOf(
                receiver("a", 1, 0, mouthWidth = 1, capacity = 1),
                receiver("b", 1, 2, mouthWidth = 1, capacity = 1),
            ),
        )
        val game = controller(state)
        // b: 2 -> 1 leaves a's mouth [0,1) and b's [1,2) touching, never overlapping.
        val slide = slide(game, "b", SlideDirection.LEFT)
        assertTrue(slide.accepted)
        assertEquals(1, slide.state.receivers.single { it.id == "b" }.column)
        // a: 0 -> 1 would overlap b's [1,2).
        val blocked = slide(game, "a", SlideDirection.RIGHT)
        assertEquals("MOVE_BLOCKED", blocked.rejectionCode)
    }

    @Test
    fun `rejection precedence is GAME_FINISHED then UNKNOWN_RECEIVER then MOVE_OUT_OF_BOUNDS then MOVE_BLOCKED`() {
        val state = testState(
            rows = listOf(
                "#1.#",
                "####",
            ),
            receivers = listOf(
                receiver("edge", 1, 0, mouthWidth = 1, capacity = 1),
                receiver("mid", 1, 1, mouthWidth = 1, capacity = 1),
            ),
        )
        val game = controller(state)
        // Unknown receiver beats every movement check.
        assertEquals("UNKNOWN_RECEIVER", slide(game, "ghost", SlideDirection.RIGHT).rejectionCode)
        // Bounds beat overlap: receiver at column 0, moving left is out of bounds even though the
        // neighbour also claims that ground.
        assertEquals("MOVE_OUT_OF_BOUNDS", slide(game, "edge", SlideDirection.LEFT).rejectionCode)
        assertEquals("MOVE_BLOCKED", slide(game, "edge", SlideDirection.RIGHT).rejectionCode)

        // Terminal beats everything, including an unknown id.
        val won = testState(
            rows = listOf("#"),
            receivers = listOf(receiver("a", 1, 0, capacity = 1, filled = 1)),
            grainsReceived = 1,
            outcome = Outcome.WON,
        )
        val terminal = SandPitsMode().create(testLevel(won.copy(outcome = Outcome.RUNNING)), won)
        assertEquals(
            "GAME_FINISHED",
            terminal.dispatch(SandPitsAction.MoveReceiver("ghost", SlideDirection.LEFT)).rejectionCode,
        )
    }

    @Test
    fun `terminal states reject dispatches and steps without mutation`() {
        val won = testState(
            rows = listOf("#"),
            receivers = listOf(receiver("a", 1, 0, capacity = 1, filled = 1)),
            grainsReceived = 1,
            outcome = Outcome.WON,
        )
        val lost = testState(
            rows = listOf("#1"),
            receivers = listOf(receiver("a", 2, 0, capacity = 3)),
            outcome = Outcome.LOST,
        )
        for (terminalState in listOf(won, lost)) {
            val game = SandPitsMode().create(
                testLevel(terminalState.copy(outcome = Outcome.RUNNING)),
                terminalState,
            )
            assertSame(terminalState, game.state)
            val dispatched = game.dispatch(SandPitsAction.MoveReceiver("a", SlideDirection.RIGHT))
            assertEquals(false, dispatched.accepted)
            assertEquals("GAME_FINISHED", dispatched.rejectionCode)
            assertSame(terminalState, dispatched.state)
            val stepped = game.step()
            assertSame(terminalState, stepped.state)
            assertTrue(stepped.changes.isEmpty())
            assertSame(terminalState, game.state)
        }
    }

    @Test
    fun `restored field dimensions must match the level`() {
        val initial = testState(
            rows = listOf(
                "#1#",
                "###",
            ),
            receivers = listOf(receiver("a", 1, 0, capacity = 1)),
        )
        val wrong = testState(
            rows = listOf(
                "#1##",
                "####",
            ),
            receivers = listOf(receiver("a", 1, 0, capacity = 1)),
        )
        var threw = false
        try {
            SandPitsMode().create(testLevel(initial), wrong)
        } catch (expected: IllegalArgumentException) {
            threw = true
        }
        assertTrue("a restored field with different dimensions must be rejected", threw)
    }

    @Test
    fun `a restored state keeps its outcome verbatim instead of re-deriving it`() {
        val lost = testState(
            rows = listOf("#1"),
            receivers = listOf(receiver("a", 2, 0, capacity = 3)),
            outcome = Outcome.LOST,
        )
        val game = SandPitsMode().create(testLevel(lost.copy(outcome = Outcome.RUNNING)), lost)
        assertSame(lost, game.state)
        assertEquals("GAME_FINISHED", game.dispatch(SandPitsAction.MoveReceiver("a", SlideDirection.RIGHT)).rejectionCode)
        assertTrue(game.step().changes.isEmpty())
    }

    @Test
    fun `a restored mid-run state produces exactly the same future as the original run`() {
        // Two grains falling in a width-4 field; the left receiver is slid (away and back) between
        // deliveries so the restore covers a mid-flight action.
        val state = testState(
            rows = listOf(
                "1..1",
                "....",
                "....",
                "....",
            ),
            receivers = listOf(
                receiver("a", 1, 0, mouthWidth = 1, capacity = 1),
                receiver("b", 1, 3, mouthWidth = 1, capacity = 1),
            ),
        )
        val level = testLevel(state)

        val acts: List<(SandPitsController) -> Unit> = listOf(
            { it.step() },
            { it.step() },
            { it.step() }, // the left grain exits and fills receiver a
            { slide(it, "a", SlideDirection.RIGHT) },
            { slide(it, "a", SlideDirection.LEFT) },
            { it.step() },
            { it.step() },
            { it.step() }, // the right grain exits and fills receiver b -> win
        )

        val original = SandPitsMode().create(level, null) as SandPitsController
        acts.forEach { it(original) }
        assertEquals(Outcome.WON, original.state.outcome)

        for (cut in 1 until acts.size) {
            val partial = SandPitsMode().create(level, null) as SandPitsController
            acts.take(cut).forEach { it(partial) }
            val snapshot = partial.state
            val resumed = SandPitsMode().create(level, snapshot) as SandPitsController
            acts.drop(cut).forEach { it(resumed) }
            assertEquals("restoring after $cut acts diverged", original.state, resumed.state)
            assertEquals(Outcome.WON, resumed.state.outcome)
        }
    }

    @Test
    fun `every step conserves grains and moves each grain at most one cell`() {
        val state = testState(
            rows = listOf(
                ".2.",
                "1..",
                "...",
            ),
            receivers = listOf(receiver("a", 1, 1, capacity = 1)),
        )
        val game = controller(state)
        var guard = 0
        while (game.state.outcome == Outcome.RUNNING && guard++ < 64) {
            val before = game.state
            val beforeGrains = before.cells.count { it is SandPitsCell.Grain }
            val beforeColors = before.cells.filterIsInstance<SandPitsCell.Grain>()
                .groupingBy { it.color }.eachCount()
            val result = game.step()
            val after = result.state

            assertTrue("conservation must hold at every step boundary", after.conservation().balanced)
            assertEquals(before.grainsInitial, after.grainsInitial)
            for (change in result.changes.filterIsInstance<SandPitsChange.GrainMoved>()) {
                assertEquals("exactly one row per step", 1, change.to.row - change.from.row)
                assertTrue("at most one column per step", Math.abs(change.to.column - change.from.column) <= 1)
            }
            val exits = result.changes.count {
                it is SandPitsChange.GrainReceived || it is SandPitsChange.GrainLost
            }
            val afterGrains = after.cells.count { it is SandPitsCell.Grain }
            assertEquals("only exits remove grains from the field", beforeGrains - afterGrains, exits)
            val afterColors = after.cells.filterIsInstance<SandPitsCell.Grain>()
                .groupingBy { it.color }.eachCount()
            // Colour multiset may only lose the exiting grains, never mutate a colour in place.
            for ((color, count) in afterColors) {
                assertTrue(
                    "colour $color must not grow inside the field",
                    count <= (beforeColors[color] ?: 0),
                )
            }
        }
        assertTrue("the puzzle drains out of RUNNING", guard <= 64)
        assertTrue("a drained field ends the game", game.state.outcome != Outcome.RUNNING)
        assertTrue("conservation still balances at the end", game.state.conservation().balanced)
    }
}