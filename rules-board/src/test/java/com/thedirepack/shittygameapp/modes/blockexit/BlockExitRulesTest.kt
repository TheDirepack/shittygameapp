package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.GridPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockExitRulesTest {

    private fun pos(row: Int, column: Int) = GridPosition(row, column)

    private fun stateWith(
        exits: List<Exit>,
        vararg pieces: BlockExitPiece,
        width: Int = 6,
        height: Int = 6,
    ) = BlockExitFixtures.state(width = width, height = height, exits = exits, pieces = pieces.toList())

    private fun slide(
        state: BlockExitState,
        pieceId: String,
        direction: Direction,
        distance: Int,
    ): BlockExitRules.SlideOutcome {
        val piece = state.pieces.first { it.id == pieceId }
        val outcome = BlockExitRules.slide(state, piece, direction, distance)
        if (outcome is BlockExitRules.SlideOutcome.Rejected) {
            assertEquals(
                "a rejected slide must leave the piece untouched",
                state.pieces.first { it.id == pieceId },
                piece,
            )
        }
        return outcome
    }

    @Test
    fun `slide moves a piece by exactly the requested distance`() {
        val state = stateWith(exits = emptyList(), BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1))
        val outcome = slide(state, "p1", Direction.RIGHT, 2)
        val moved = (outcome as BlockExitRules.SlideOutcome.Slid).piece
        assertEquals(listOf(pos(2, 2), pos(2, 3)), moved.cells)
    }

    @Test
    fun `a long move travels every free cell until the blocker`() {
        val state = stateWith(
            exits = emptyList(),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
            BlockExitFixtures.piece("b", 9, 2 to 4, required = false),
        )
        val outcome = slide(state, "p1", Direction.RIGHT, 2)
        val moved = (outcome as BlockExitRules.SlideOutcome.Slid).piece
        // Stops flush against the blocker instead of reaching the boundary.
        assertEquals(listOf(pos(2, 2), pos(2, 3)), moved.cells)
    }

    @Test
    fun `a slide into any occupied cell is rejected atomically`() {
        val state = stateWith(
            exits = emptyList(),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
            BlockExitFixtures.piece("b", 9, 2 to 4, required = false),
        )
        val outcome = slide(state, "p1", Direction.RIGHT, 3)
        assertEquals(BlockExitRejection.BLOCKED, (outcome as BlockExitRules.SlideOutcome.Rejected).code)
        assertEquals(listOf(pos(2, 0), pos(2, 1)), state.pieces.first { it.id == "p1" }.cells)
    }

    @Test
    fun `a multi-cell slide never blocks on its own previous cells`() {
        val state = stateWith(exits = emptyList(), BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1))
        val outcome = slide(state, "p1", Direction.RIGHT, 1)
        val moved = (outcome as BlockExitRules.SlideOutcome.Slid).piece
        assertEquals(listOf(pos(2, 1), pos(2, 2)), moved.cells)
    }

    @Test
    fun `a piece leaves through a compatible door regardless of remaining distance`() {
        val exit = BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2)
        val flush = stateWith(exits = listOf(exit), BlockExitFixtures.piece("p1", 1, 2 to 4, 2 to 5))
        assertEquals(
            BlockExitRules.SlideOutcome.Exited(exit),
            slide(flush, "p1", Direction.RIGHT, 1),
        )
        val far = stateWith(exits = listOf(exit), BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1))
        assertEquals(
            BlockExitRules.SlideOutcome.Exited(exit),
            slide(far, "p1", Direction.RIGHT, 99),
        )
    }

    @Test
    fun `a wrong-colored door rejects the exit and keeps the piece`() {
        val state = stateWith(
            exits = listOf(BlockExitFixtures.exit("e1", 2, Direction.RIGHT, 2)),
            BlockExitFixtures.piece("p1", 1, 2 to 4, 2 to 5),
        )
        val outcome = slide(state, "p1", Direction.RIGHT, 1)
        assertEquals(BlockExitRejection.EXIT_COLOR_MISMATCH, (outcome as BlockExitRules.SlideOutcome.Rejected).code)
        assertEquals(listOf(pos(2, 4), pos(2, 5)), state.pieces.first { it.id == "p1" }.cells)
    }

    @Test
    fun `a line without a door rejects the exit`() {
        val state = stateWith(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 3)),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
        )
        val outcome = slide(state, "p1", Direction.RIGHT, 9)
        assertEquals(BlockExitRejection.EXIT_NOT_ALIGNED, (outcome as BlockExitRules.SlideOutcome.Rejected).code)
    }

    @Test
    fun `a door on the opposite side does not catch the piece`() {
        val state = stateWith(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.LEFT, 2)),
            BlockExitFixtures.piece("p1", 1, 2 to 4, 2 to 5),
        )
        val outcome = slide(state, "p1", Direction.RIGHT, 1)
        assertEquals(BlockExitRejection.EXIT_NOT_ALIGNED, (outcome as BlockExitRules.SlideOutcome.Rejected).code)
    }

    @Test
    fun `a wide body cannot clear a one-cell door`() {
        val state = stateWith(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2)),
            BlockExitFixtures.piece("p1", 1, 1 to 0, 1 to 1, 2 to 0, 2 to 1),
        )
        val outcome = slide(state, "p1", Direction.RIGHT, 9)
        assertEquals(BlockExitRejection.EXIT_NOT_ALIGNED, (outcome as BlockExitRules.SlideOutcome.Rejected).code)
        // Nothing was clipped: the whole body is still where it started.
        assertEquals(
            listOf(pos(1, 0), pos(1, 1), pos(2, 0), pos(2, 1)),
            state.pieces.first { it.id == "p1" }.cells,
        )
    }

    @Test
    fun `a horizontal piece sliding vertically is not aligned with vertical doors`() {
        val state = stateWith(
            exits = listOf(
                BlockExitFixtures.exit("e1", 1, Direction.DOWN, 0),
                BlockExitFixtures.exit("e2", 1, Direction.DOWN, 1),
            ),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
        )
        val outcome = slide(state, "p1", Direction.DOWN, 9)
        assertEquals(BlockExitRejection.EXIT_NOT_ALIGNED, (outcome as BlockExitRules.SlideOutcome.Rejected).code)
    }

    @Test
    fun `a single-cell piece exits through any matching door`() {
        val right = stateWith(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2)),
            BlockExitFixtures.piece("p1", 1, 2 to 5),
        )
        assertEquals(
            BlockExitRules.SlideOutcome.Exited(BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2)),
            slide(right, "p1", Direction.RIGHT, 1),
        )
        val down = stateWith(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.DOWN, 3)),
            BlockExitFixtures.piece("p1", 1, 5 to 3),
        )
        val outcome = slide(down, "p1", Direction.DOWN, 1)
        assertTrue(outcome is BlockExitRules.SlideOutcome.Exited)
    }

    @Test
    fun `all four sides accept an aligned matching exit`() {
        val left = stateWith(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.LEFT, 2)),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
        )
        assertTrue(slide(left, "p1", Direction.LEFT, 1) is BlockExitRules.SlideOutcome.Exited)

        val up = stateWith(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.UP, 3)),
            BlockExitFixtures.piece("p1", 1, 0 to 3, 1 to 3),
        )
        assertTrue(slide(up, "p1", Direction.UP, 1) is BlockExitRules.SlideOutcome.Exited)

        val down = stateWith(
            exits = listOf(BlockExitFixtures.exit("e1", 1, Direction.DOWN, 3)),
            BlockExitFixtures.piece("p1", 1, 4 to 3, 5 to 3),
        )
        assertTrue(slide(down, "p1", Direction.DOWN, 1) is BlockExitRules.SlideOutcome.Exited)
    }

    @Test
    fun `removeFromBoard drops only the named piece`() {
        val state = stateWith(
            exits = emptyList(),
            BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
            BlockExitFixtures.piece("p2", 2, 4 to 4, 4 to 5),
        )
        val reduced = BlockExitRules.removeFromBoard(state, "p1")
        assertEquals(listOf("p2"), reduced.pieces.map { it.id })
        assertEquals(state.exits, reduced.exits)
        assertEquals(state.width, reduced.width)
        assertEquals(state.height, reduced.height)
    }
}
