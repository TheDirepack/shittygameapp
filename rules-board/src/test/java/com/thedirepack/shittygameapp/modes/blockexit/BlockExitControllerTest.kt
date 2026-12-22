package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockExitControllerTest {

    private fun pos(row: Int, column: Int) = GridPosition(row, column)

    private fun controller(
        exits: List<Exit>,
        vararg pieces: BlockExitPiece,
        width: Int = 6,
        height: Int = 6,
    ): BlockExitController = BlockExitFixtures.controller(
        exits = exits,
        pieces = pieces.toList(),
        width = width,
        height = height,
    )

    private fun slide(pieceId: String, direction: Direction, distance: Int) =
        BlockExitAction.Slide(pieceId, direction, distance)

    @Test
    fun `accepted slide pushes an undo entry and undo restores the exact layout`() {
        val game = controller(
            exits = emptyList(),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
            BlockExitFixtures.piece("b", 9, 4 to 4, required = false),
        )
        val before = game.state

        val moved = game.dispatch(slide("p1", Direction.RIGHT, 2))

        assertTrue(moved.accepted)
        assertEquals(null, moved.rejectionCode)
        assertEquals(listOf(pos(2, 2), pos(2, 3)), moved.state.pieces.first { it.id == "p1" }.cells)
        assertEquals(1, moved.state.undoStack.size)
        assertEquals(before.pieces, moved.state.undoStack.single().pieces)
        assertEquals(before.outcome, moved.state.undoStack.single().outcome)
        assertEquals(Outcome.RUNNING, moved.state.outcome)
        assertSame(moved.state, game.state)

        val undone = game.dispatch(BlockExitAction.Undo)
        assertTrue(undone.accepted)
        assertEquals(before.pieces, undone.state.pieces)
        assertEquals(before.outcome, undone.state.outcome)
        assertEquals(emptyList<BlockExitUndoEntry>(), undone.state.undoStack)
        assertSame(undone.state, game.state)
    }

    @Test
    fun `undo is strictly last-in-first-out across several slides`() {
        val game = controller(
            exits = emptyList(),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
            BlockExitFixtures.piece("p2", 2, 0 to 4, 1 to 4),
            BlockExitFixtures.piece("b", 9, 4 to 0, 4 to 1, required = false),
        )
        val initial = game.state

        assertTrue(game.dispatch(slide("p1", Direction.RIGHT, 2)).accepted)
        assertTrue(game.dispatch(slide("p2", Direction.DOWN, 3)).accepted)
        assertEquals(2, game.state.undoStack.size)

        assertTrue(game.dispatch(BlockExitAction.Undo).accepted)
        assertEquals(listOf(pos(0, 4), pos(1, 4)), game.state.pieces.first { it.id == "p2" }.cells)
        assertTrue(game.dispatch(BlockExitAction.Undo).accepted)
        assertEquals(initial.pieces, game.state.pieces)
        assertEquals(emptyList<BlockExitUndoEntry>(), game.state.undoStack)

        val drainedHistory = game.state
        val nothingLeft = game.dispatch(BlockExitAction.Undo)
        assertFalse(nothingLeft.accepted)
        assertEquals(BlockExitRejection.NOTHING_TO_UNDO.code, nothingLeft.rejectionCode)
        assertSame(drainedHistory, nothingLeft.state)
        assertSame(drainedHistory, game.state)
    }

    @Test
    fun `a blocked slide is rejected atomically and leaves every piece untouched`() {
        val game = controller(
            exits = emptyList(),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
            BlockExitFixtures.piece("b", 9, 2 to 4, required = false),
        )
        val before = game.state

        val blocked = game.dispatch(slide("p1", Direction.RIGHT, 3))

        assertFalse(blocked.accepted)
        assertEquals(BlockExitRejection.BLOCKED.code, blocked.rejectionCode)
        assertSame(before, blocked.state)
        assertSame(before, game.state)
        assertTrue(before.undoStack.isEmpty())
        assertTrue(before.pendingChanges.isEmpty())
    }

    @Test
    fun `unknown piece and non-positive distance are rejected without mutation`() {
        val game = controller(emptyList(), BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1))
        val before = game.state

        val unknown = game.dispatch(slide("nope", Direction.RIGHT, 1))
        assertFalse(unknown.accepted)
        assertEquals(BlockExitRejection.PIECE_NOT_FOUND.code, unknown.rejectionCode)
        assertSame(before, unknown.state)

        for (distance in listOf(0, -3)) {
            val zero = game.dispatch(slide("p1", Direction.RIGHT, distance))
            assertFalse(zero.accepted)
            assertEquals(BlockExitRejection.INVALID_DISTANCE.code, zero.rejectionCode)
            assertSame(before, zero.state)
        }
        assertSame(before, game.state)
        assertTrue(before.undoStack.isEmpty())
    }

    @Test
    fun `a piece exits through a compatible door and the board loses it atomically`() {
        val exit = BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2)
        val game = controller(
            exits = listOf(exit),
            BlockExitFixtures.piece("p1", 1, 2 to 2, 2 to 3),
            BlockExitFixtures.piece("keep", 2, 0 to 0, 1 to 0),
            BlockExitFixtures.piece("b", 9, 4 to 0, 4 to 1, required = false),
        )

        val exited = game.dispatch(slide("p1", Direction.RIGHT, 99))

        assertTrue(exited.accepted)
        assertEquals(listOf("keep", "b"), exited.state.pieces.map { it.id })
        assertEquals(Outcome.RUNNING, exited.state.outcome)
        assertEquals(1, exited.state.undoStack.size)
        assertEquals(
            listOf(BlockExitChange.Exited(pieceId = "p1", exitId = "e1", color = ColorId(1))),
            exited.state.pendingChanges,
        )

        // Undo brings the piece back exactly where it was.
        val undone = game.dispatch(BlockExitAction.Undo)
        assertTrue(undone.accepted)
        assertEquals(listOf("p1", "keep", "b"), undone.state.pieces.map { it.id })
        assertEquals(listOf(pos(2, 2), pos(2, 3)), undone.state.pieces.first { it.id == "p1" }.cells)
        assertEquals(
            listOf(
                BlockExitChange.Exited(pieceId = "p1", exitId = "e1", color = ColorId(1)),
                BlockExitChange.Undone,
            ),
            undone.state.pendingChanges,
        )
    }

    @Test
    fun `a wrong colored door rejects the exit and keeps every piece`() {
        val game = controller(
            exits = listOf(BlockExitFixtures.exit("e1", 2, Direction.RIGHT, 2)),
            BlockExitFixtures.piece("p1", 1, 2 to 2, 2 to 3),
        )
        val before = game.state

        // Two slides reach the edge; the third step is the one that meets the door.
        val rejected = game.dispatch(slide("p1", Direction.RIGHT, 3))

        assertFalse(rejected.accepted)
        assertEquals(BlockExitRejection.EXIT_COLOR_MISMATCH.code, rejected.rejectionCode)
        assertSame(before, rejected.state)
        assertSame(before, game.state)
    }

    @Test
    fun `the last required piece leaving wins and locks the game`() {
        val game = controller(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2)),
            BlockExitFixtures.piece("p1", 1, 2 to 2, 2 to 3),
        )

        val won = game.dispatch(slide("p1", Direction.RIGHT, 4))

        assertTrue(won.accepted)
        assertEquals(Outcome.WON, won.state.outcome)
        assertTrue(won.state.pieces.isEmpty())
        assertEquals(
            listOf(
                BlockExitChange.Exited(pieceId = "p1", exitId = "e1", color = ColorId(1)),
                BlockExitChange.OutcomeChanged(Outcome.RUNNING, Outcome.WON),
            ),
            won.state.pendingChanges,
        )

        val afterSlide = game.dispatch(slide("p1", Direction.RIGHT, 1))
        assertFalse(afterSlide.accepted)
        assertEquals(BlockExitRejection.GAME_FINISHED.code, afterSlide.rejectionCode)
        assertSame(won.state, afterSlide.state)
        assertSame(won.state, game.state)

        val afterUndo = game.dispatch(BlockExitAction.Undo)
        assertFalse(afterUndo.accepted)
        assertEquals(BlockExitRejection.GAME_FINISHED.code, afterUndo.rejectionCode)
        assertSame(won.state, afterUndo.state)
    }

    @Test
    fun `a blocker leaving through a compatible door never wins the game`() {
        val game = controller(
            exits = listOf(BlockExitFixtures.exit("e1", 9, Direction.RIGHT, 4)),
            BlockExitFixtures.piece("keep", 1, 0 to 0, 1 to 0),
            BlockExitFixtures.piece("blocker", 9, 4 to 4, 4 to 5, required = false),
        )

        val exited = game.dispatch(slide("blocker", Direction.RIGHT, 2))

        assertTrue(exited.accepted)
        assertEquals(Outcome.RUNNING, exited.state.outcome)
        assertEquals(listOf("keep"), exited.state.pieces.map { it.id })
    }

    @Test
    fun `step drains buffered changes in stable order and is a no-op afterwards`() {
        val game = controller(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2)),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
        )

        val moved = game.dispatch(slide("p1", Direction.RIGHT, 1))
        assertTrue(moved.accepted)
        val expectedMove = BlockExitChange.Moved(
            pieceId = "p1",
            fromCells = setOf(pos(2, 0), pos(2, 1)),
            toCells = setOf(pos(2, 1), pos(2, 2)),
        )
        assertEquals(listOf(expectedMove), moved.state.pendingChanges)

        val drained = game.step()
        assertEquals(listOf(expectedMove), drained.changes)
        assertEquals(emptyList<BlockExitChange>(), drained.state.pendingChanges)

        val noop = game.step()
        assertEquals(emptyList<BlockExitChange>(), noop.changes)
        assertSame(drained.state, noop.state)

        val won = game.dispatch(slide("p1", Direction.RIGHT, 4))
        assertTrue(won.accepted)
        val exitDrain = game.step()
        assertEquals(
            listOf(
                BlockExitChange.Exited("p1", "e1", ColorId(1)),
                BlockExitChange.OutcomeChanged(Outcome.RUNNING, Outcome.WON),
            ),
            exitDrain.changes,
        )
        // step remains legal after the win so the final changes can be collected.
        val afterWin = game.step()
        assertEquals(emptyList<BlockExitChange>(), afterWin.changes)
        assertSame(exitDrain.state, afterWin.state)
    }

    @Test
    fun `step with nothing buffered is a documented no-op`() {
        val game = controller(emptyList(), BlockExitFixtures.piece("p1", 1, 0 to 0, 0 to 1))
        val before = game.state
        val result = game.step()
        assertEquals(emptyList<BlockExitChange>(), result.changes)
        assertSame(before, result.state)
        assertSame(before, game.state)
    }

    @Test
    fun `a piece may leave through every one of the four sides`() {
        val left = controller(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.LEFT, 2)),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
        )
        assertTrue(left.dispatch(slide("p1", Direction.LEFT, 1)).accepted)
        assertEquals(Outcome.WON, left.state.outcome)

        val up = controller(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.UP, 3)),
            BlockExitFixtures.piece("p1", 1, 0 to 3, 1 to 3),
        )
        assertTrue(up.dispatch(slide("p1", Direction.UP, 1)).accepted)
        assertEquals(Outcome.WON, up.state.outcome)

        val down = controller(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.DOWN, 3)),
            BlockExitFixtures.piece("p1", 1, 4 to 3, 5 to 3),
        )
        assertTrue(down.dispatch(slide("p1", Direction.DOWN, 1)).accepted)
        assertEquals(Outcome.WON, down.state.outcome)

        val right = controller(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2)),
            BlockExitFixtures.piece("p1", 1, 2 to 4, 2 to 5),
        )
        assertTrue(right.dispatch(slide("p1", Direction.RIGHT, 1)).accepted)
        assertEquals(Outcome.WON, right.state.outcome)
    }

    @Test
    fun `a long slide into a blocker is rejected atomically instead of clipping through it`() {
        val game = controller(
            exits = emptyList(),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
            BlockExitFixtures.piece("b", 9, 2 to 3, required = false),
        )

        val before = game.state

        val blocked = game.dispatch(slide("p1", Direction.RIGHT, 99))

        assertFalse(blocked.accepted)
        assertEquals(BlockExitRejection.BLOCKED.code, blocked.rejectionCode)
        assertSame(before, game.state)
    }

    @Test
    fun `state invariants fail fast for corrupt snapshots`() {
        try {
            BlockExitFixtures.state(
                exits = emptyList(),
                pieces = listOf(
                    BlockExitFixtures.piece("a", 1, 0 to 0),
                    BlockExitFixtures.piece("a", 1, 5 to 5),
                ),
            )
            org.junit.Assert.fail("duplicate piece ids must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
        try {
            BlockExitFixtures.state(
                exits = emptyList(),
                pieces = listOf(
                    BlockExitFixtures.piece("a", 1, 0 to 0),
                    BlockExitFixtures.piece("b", 1, 0 to 0),
                ),
            )
            org.junit.Assert.fail("overlapping pieces must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
        try {
            BlockExitFixtures.state(
                exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 6)),
                pieces = listOf(BlockExitFixtures.piece("a", 1, 0 to 0)),
            )
            org.junit.Assert.fail("an exit index outside the board must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
        try {
            BlockExitFixtures.state(
                exits = listOf(
                    BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2),
                    BlockExitFixtures.exit("e2", 1, Direction.RIGHT, 2),
                ),
                pieces = listOf(BlockExitFixtures.piece("a", 1, 0 to 0)),
            )
            org.junit.Assert.fail("duplicate exit slots must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
    }
}
