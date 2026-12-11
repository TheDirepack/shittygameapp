package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeBoardRestoreTest {

    private sealed interface Op {
        data class Fixed(val action: ShapeBoardAction) : Op
        data class FirstFitOf(val offerId: String) : Op
    }

    private fun apply(
        controller: GameController<ShapeBoardState, ShapeBoardAction, ShapeBoardChange>,
        op: Op,
    ): ShapeBoardState =
        when (op) {
            is Op.Fixed -> controller.dispatch(op.action).state
            is Op.FirstFitOf -> {
                val action = firstFitAction(controller.state, op.offerId)
                if (action == null) controller.state else controller.dispatch(action).state
            }
        }

    private fun newGame(level: com.thedirepack.shittygameapp.core.GameLevel<ShapeBoardState, ShapeBoardAction>) =
        ShapeBoardMode().create(level)

    @Test
    fun `restored game reproduces the exact future trajectory across a refill`() {
        val state = testState(
            ShapeBoardGrid.empty(5),
            hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO, "h2" to ShapeId.TRIO),
        )
        val level = levelFor(state, seed = 9L, levelIndex = 3)
        val ops = listOf(
            Op.Fixed(ShapeBoardAction.Place("h0", 0, 0, 0)),
            Op.Fixed(ShapeBoardAction.Place("h1", 1, 2, 0)),
            Op.Fixed(ShapeBoardAction.Place("h2", 0, 4, 2)),
            Op.FirstFitOf("r0"),
            Op.FirstFitOf("r1"),
            Op.FirstFitOf("r2"),
        )

        val reference = newGame(level)
        val referenceStates = mutableListOf(reference.state)
        for (op in ops) referenceStates += apply(reference, op)

        // The script must cross a deterministic refill boundary.
        assertEquals(3, referenceStates[3].nextBagIndex)

        for (checkpoint in referenceStates.indices) {
            val replay = newGame(level)
            for (op in ops.take(checkpoint)) apply(replay, op)
            val snapshot = replay.state
            assertEquals("snapshot $checkpoint", referenceStates[checkpoint], snapshot)

            val restored = ShapeBoardMode().create(level, snapshot)
            assertEquals("snapshot $checkpoint", snapshot, restored.state)
            val tail = mutableListOf(restored.state)
            for (op in ops.drop(checkpoint)) tail += apply(restored, op)
            assertEquals("checkpoint $checkpoint", referenceStates.drop(checkpoint), tail)
        }
    }

    @Test
    fun `restored bag cursor yields identical future refills`() {
        val state = testState(
            ShapeBoardGrid.empty(5),
            hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO, "h2" to ShapeId.TRIO),
        )
        val level = levelFor(state, seed = 21L, levelIndex = 4)
        val ops = listOf(
            Op.Fixed(ShapeBoardAction.Place("h0", 0, 0, 0)),
            Op.Fixed(ShapeBoardAction.Place("h1", 1, 2, 0)),
            Op.Fixed(ShapeBoardAction.Place("h2", 0, 4, 2)),
        )

        val reference = newGame(level)
        for (op in ops) apply(reference, op)
        val postRefill = reference.state
        assertEquals(3, postRefill.nextBagIndex)
        assertEquals(listOf("r0", "r1", "r2"), postRefill.offers.map { it.id })

        val restored = ShapeBoardMode().create(level, postRefill)
        assertEquals(postRefill, restored.state)

        val referenceTail = mutableListOf(reference.state)
        for (offerId in listOf("r0", "r1", "r2")) referenceTail += apply(reference, Op.FirstFitOf(offerId))
        val restoredTail = mutableListOf(restored.state)
        for (offerId in listOf("r0", "r1", "r2")) restoredTail += apply(restored, Op.FirstFitOf(offerId))

        assertEquals("bag cursor and offer stream must continue identically after restore", referenceTail, restoredTail)
        assertTrue(restoredTail.last().nextBagIndex >= 3)
    }

    @Test
    fun `terminal states restore exactly and reject further play`() {
        val winLevel = levelFor(
            testState(
                ShapeBoardGrid(5, cells(0 to 0, 0 to 1, 0 to 2, 0 to 3)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO),
                target = ShapeBoardTarget.Lines(toWin = 1),
            ),
        )
        val winner = newGame(winLevel)
        assertTrue(winner.dispatch(ShapeBoardAction.Place("h0", 0, 0, 4)).accepted)
        val won = winner.state
        assertEquals(Outcome.WON, won.outcome)

        val restoredWin = ShapeBoardMode().create(winLevel, won)
        assertEquals(won, restoredWin.state)
        val winAttempt = restoredWin.dispatch(ShapeBoardAction.Place("h1", 0, 0, 0))
        assertFalse(winAttempt.accepted)
        assertEquals(ShapeBoardRejections.GAME_FINISHED, winAttempt.rejectionCode)
        assertSame(won, winAttempt.state)
        assertSame(won, restoredWin.step().state)

        val lossLevel = levelFor(
            testState(
                ShapeBoardGrid(5, cells(1 to 1, 1 to 4, 4 to 1, 4 to 4)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.SQUARE3),
            ),
            seed = 5L,
            levelIndex = 1,
        )
        val loser = newGame(lossLevel)
        assertTrue(loser.dispatch(ShapeBoardAction.Place("h0", 0, 0, 0)).accepted)
        val lost = loser.state
        assertEquals(Outcome.LOST, lost.outcome)

        val restoredLoss = ShapeBoardMode().create(lossLevel, lost)
        assertEquals(lost, restoredLoss.state)
        val lossAttempt = restoredLoss.dispatch(ShapeBoardAction.Place("h1", 0, 0, 0))
        assertFalse(lossAttempt.accepted)
        assertEquals(ShapeBoardRejections.GAME_FINISHED, lossAttempt.rejectionCode)
        assertSame(lost, lossAttempt.state)
        assertSame(lost, restoredLoss.step().state)
    }

    @Test
    fun `restore takes the state exactly as given without recomputing outcomes`() {
        // A hand-built RUNNING state whose offers fit nowhere must stay RUNNING after
        // restore: outcome changes only through accepted actions, never at restore.
        val frozen = testState(
            ShapeBoardGrid(5, cells(1 to 1, 1 to 4, 4 to 1, 4 to 4)),
            hand("h0" to ShapeId.SQUARE3),
        )
        val level = levelFor(frozen, seed = 3L, levelIndex = 0)

        val restored = ShapeBoardMode().create(level, frozen)
        assertEquals(Outcome.RUNNING, restored.state.outcome)
        assertEquals(frozen, restored.state)

        val attempt = restored.dispatch(ShapeBoardAction.Place("unknown", 0, 0, 0))
        assertFalse(attempt.accepted)
        assertEquals("no outcome recompute may turn this into GAME_FINISHED", ShapeBoardRejections.UNKNOWN_OFFER, attempt.rejectionCode)
        assertSame(frozen, attempt.state)
    }

    @Test
    fun `restore rejects states with a mismatched grid size or target`() {
        val level = levelFor(testState(ShapeBoardGrid.empty(5), hand("h0" to ShapeId.SINGLE)))

        val wrongSize = testState(ShapeBoardGrid.empty(6), hand("h0" to ShapeId.SINGLE))
        assertThrows(IllegalArgumentException::class.java) { ShapeBoardMode().create(level, wrongSize) }

        val wrongTarget = testState(
            ShapeBoardGrid.empty(5),
            hand("h0" to ShapeId.SINGLE),
            target = ShapeBoardTarget.Lines(toWin = 1),
        )
        assertThrows(IllegalArgumentException::class.java) { ShapeBoardMode().create(level, wrongTarget) }
    }
}
