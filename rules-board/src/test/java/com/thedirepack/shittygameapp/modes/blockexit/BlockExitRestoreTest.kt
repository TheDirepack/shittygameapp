package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockExitRestoreTest {

    private fun level(
        exits: List<Exit>,
        pieces: List<BlockExitPiece>,
        width: Int = 6,
        height: Int = 6,
        witness: List<BlockExitAction> = emptyList(),
    ): GameLevel<BlockExitState, BlockExitAction> =
        BlockExitFixtures.level(exits, pieces, width, height, witness)

    private fun board() = listOf(
        BlockExitFixtures.piece("p1", 1, 2 to 0, 2 to 1),
        BlockExitFixtures.piece("p2", 2, 0 to 4, 1 to 4),
        BlockExitFixtures.piece("blocker", 9, 4 to 0, 4 to 1, required = false),
    )

    private fun exits() = listOf(
        BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 2),
        BlockExitFixtures.exit("e2", 2, Direction.DOWN, 4),
    )

    private fun actions() = listOf(
        BlockExitAction.Slide("p1", Direction.RIGHT, 1),
        BlockExitAction.Slide("p2", Direction.DOWN, 2),
        BlockExitAction.Undo,
        BlockExitAction.Slide("p2", Direction.DOWN, 2),
        BlockExitAction.Slide("p2", Direction.DOWN, 99),
        BlockExitAction.Slide("p1", Direction.RIGHT, 99),
    )

    @Test
    fun `restore preserves an in-progress game exactly`() {
        val level = level(exits(), board())
        val original = BlockExitController(level)
        assertTrue(original.dispatch(BlockExitAction.Slide("p1", Direction.RIGHT, 1)).accepted)
        val snapshot = original.state

        val restored = BlockExitController(level, snapshot)
        assertSame(snapshot, restored.state)
        assertEquals(1, restored.state.undoStack.size)
        assertEquals(listOf("p1", "p2", "blocker"), restored.state.pieces.map { it.id })
    }

    @Test
    fun `restored controller reproduces the exact remaining trajectory`() {
        val level = level(exits(), board())
        val original = BlockExitController(level)
        assertTrue(original.dispatch(BlockExitAction.Slide("p1", Direction.RIGHT, 1)).accepted)
        assertTrue(original.dispatch(BlockExitAction.Slide("p2", Direction.DOWN, 2)).accepted)
        val snapshot = original.state

        val restored = BlockExitController(level, snapshot)
        for (action in actions().drop(2)) {
            val a = original.dispatch(action)
            val b = restored.dispatch(action)
            assertEquals("action $action", a.accepted, b.accepted)
            assertEquals("action $action", a.rejectionCode, b.rejectionCode)
            assertEquals("action $action", a.state, b.state)
        }
        assertEquals(Outcome.WON, restored.state.outcome)
    }

    @Test
    fun `restoring after regenerating the level finishes the remaining witness`() {
        val generated = BlockExitGenerator().generate(seed = 3L, levelIndex = 1)
        val witness = generated.witness.filterIsInstance<GameWitnessStep.Action<BlockExitAction>>().map { it.action }

        val original = BlockExitMode().create(generated, null)
        val first = witness.first()
        assertTrue(original.dispatch(first).accepted)
        val midState = original.state

        val restored = BlockExitMode().create(generated, midState)
        assertSame(midState, restored.state)
        for (action in witness.drop(1)) {
            val result = restored.dispatch(action)
            assertTrue("witness action $action must be accepted after restore", result.accepted)
        }
        assertEquals(Outcome.WON, restored.state.outcome)

        // The reference run and the restored run agree on every step including this one.
        val reference = BlockExitMode().create(generated, null)
        for (action in witness) assertTrue(reference.dispatch(action).accepted)
        assertEquals(reference.state.pieces, restored.state.pieces)
        assertEquals(reference.state.undoStack.size, restored.state.undoStack.size)
    }

    @Test
    fun `restore preserves a terminal outcome and undo stack verbatim`() {
        val won = BlockExitState(
            width = 6,
            height = 6,
            exits = exits(),
            pieces = emptyList(),
            outcome = Outcome.WON,
            undoStack = listOf(
                BlockExitUndoEntry(pieces = board(), outcome = Outcome.RUNNING),
            ),
            pendingChanges = listOf(BlockExitChange.OutcomeChanged(Outcome.RUNNING, Outcome.WON)),
        )
        val level = level(exits(), board())
        val restored = BlockExitController(level, won)

        assertSame(won, restored.state)
        val attempt = restored.dispatch(BlockExitAction.Slide("p1", Direction.RIGHT, 1))
        assertTrue(!attempt.accepted)
        assertEquals(BlockExitRejection.GAME_FINISHED.code, attempt.rejectionCode)
        assertSame(won, attempt.state)
        // The buffered win change survives the restore until it is drained.
        assertEquals(listOf(BlockExitChange.OutcomeChanged(Outcome.RUNNING, Outcome.WON)), restored.state.pendingChanges)
        val drained = restored.step()
        assertEquals(listOf(BlockExitChange.OutcomeChanged(Outcome.RUNNING, Outcome.WON)), drained.changes)
        assertEquals(won.copy(pendingChanges = emptyList()), drained.state)
    }

    @Test
    fun `restore keeps buffered pending changes until they are drained`() {
        val level = level(exits(), board())
        val original = BlockExitController(level)
        assertTrue(original.dispatch(BlockExitAction.Slide("p1", Direction.RIGHT, 1)).accepted)
        val buffered = original.state
        assertEquals(1, buffered.pendingChanges.size)

        val restored = BlockExitController(level, buffered)
        assertSame(buffered, restored.state)
        val drained = restored.step()
        assertEquals(buffered.pendingChanges, drained.changes)
        assertEquals(emptyList<BlockExitChange>(), restored.state.pendingChanges)
    }

    @Test
    fun `restore rejects states with mismatched board dimensions or exits`() {
        val level = level(exits(), board())
        val wrongWidth = BlockExitState(5, 6, exits(), board(), Outcome.RUNNING)
        assertThrows(IllegalArgumentException::class.java) { BlockExitController(level, wrongWidth) }

        val wrongExits = BlockExitState(6, 6, listOf(BlockExitFixtures.exit("e1", 1, Direction.RIGHT, 0)), board(), Outcome.RUNNING)
        assertThrows(IllegalArgumentException::class.java) { BlockExitController(level, wrongExits) }
    }

    @Test
    fun `mode create with a restored state matches direct controller restore`() {
        val level = level(exits(), board())
        val original = BlockExitMode().create(level, null)
        assertTrue(original.dispatch(BlockExitAction.Slide("p1", Direction.RIGHT, 1)).accepted)

        val viaMode = BlockExitMode().create(level, original.state)
        assertEquals(original.state, viaMode.state)
    }
}
