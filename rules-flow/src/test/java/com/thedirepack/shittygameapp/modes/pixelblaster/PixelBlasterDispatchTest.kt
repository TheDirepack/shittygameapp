package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.blaster
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.levelFor
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.state
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelBlasterDispatchTest {

    private fun dispatch(
        state: PixelBlasterState,
        id: String,
    ) = if (state.outcome == Outcome.RUNNING) {
        PixelBlasterMode().create(levelFor(state)).dispatch(PixelBlasterAction.Dispatch(id))
    } else {
        PixelBlasterMode().create(levelFor(state.copy(outcome = Outcome.RUNNING)), state)
            .dispatch(PixelBlasterAction.Dispatch(id))
    }

    @Test
    fun `accepted dispatch moves first queued blaster into lowest free belt slot`() {
        val first = blaster("b1", 1, 3)
        val second = blaster("b2", 2, 2)
        val s = state(listOf("1.1"), queue = listOf(first, second), belt = listOf(null, blaster("bX", 3, 1), null))
        val result = dispatch(s, "b1")
        assertTrue(result.accepted)
        assertEquals(listOf(second), result.state.queuedBlasters)
        assertEquals(first, result.state.belt[0])
        assertEquals("bX", result.state.belt[1]?.id)
        assertEquals(null, result.state.belt[2])
    }

    @Test
    fun `dispatch rejects second queued blaster with SOURCE_INACCESSIBLE and leaves state unchanged`() {
        val s = state(listOf("1"), queue = listOf(blaster("b1", 1, 3), blaster("b2", 2, 2)))
        val result = dispatch(s, "b2")
        assertEquals(false, result.accepted)
        assertEquals("SOURCE_INACCESSIBLE", result.rejectionCode)
        assertSame(s, result.state)
    }

    @Test
    fun `dispatch of unknown blaster is rejected with SOURCE_INACCESSIBLE`() {
        val s = state(listOf("1"), queue = listOf(blaster("b1", 1, 3)))
        val result = dispatch(s, "nope")
        assertEquals("SOURCE_INACCESSIBLE", result.rejectionCode)
        assertSame(s, result.state)
    }

    @Test
    fun `dispatch with empty queue is rejected with SOURCE_INACCESSIBLE`() {
        val s = state(listOf("1"))
        val result = dispatch(s, "b1")
        assertEquals("SOURCE_INACCESSIBLE", result.rejectionCode)
        assertSame(s, result.state)
    }

    @Test
    fun `dispatch into a full belt is rejected with SLOTS_FULL even for the first blaster`() {
        val belt = listOf(blaster("a", 1, 1), blaster("b", 2, 1))
        val s = state(listOf("12"), queue = listOf(blaster("q", 3, 1)), belt = belt)
        val result = dispatch(s, "q")
        assertEquals("SLOTS_FULL", result.rejectionCode)
        assertSame(s, result.state)
    }

    @Test
    fun `rejection precedence is GAME_FINISHED before SLOTS_FULL before SOURCE_INACCESSIBLE`() {
        val terminalBeltFull = state(
            listOf("12"),
            queue = listOf(blaster("q", 3, 1)),
            belt = listOf(blaster("a", 1, 1), blaster("b", 2, 1)),
            outcome = Outcome.WON,
        )
        // GameLevel requires a RUNNING initial state; the terminal state arrives through restore.
        val terminalController = PixelBlasterMode().create(
            levelFor(terminalBeltFull.copy(outcome = Outcome.RUNNING)),
            terminalBeltFull,
        )
        assertEquals(
            "GAME_FINISHED",
            terminalController.dispatch(PixelBlasterAction.Dispatch("wrong-id")).rejectionCode,
        )

        val fullBelt = state(
            listOf("12"),
            queue = listOf(blaster("q", 3, 1)),
            belt = listOf(blaster("a", 1, 1), blaster("b", 2, 1)),
        )
        assertEquals("SLOTS_FULL", dispatch(fullBelt, "wrong-id").rejectionCode)
    }

    @Test
    fun `dispatch after terminal outcome is rejected and never mutates`() {
        val won = state(listOf(".."), outcome = Outcome.WON)
        val lost = state(listOf("1."), outcome = Outcome.LOST)
        val wonController = PixelBlasterMode().create(levelFor(won.copy(outcome = Outcome.RUNNING)), won)
        val lostController = PixelBlasterMode().create(levelFor(lost.copy(outcome = Outcome.RUNNING)), lost)
        assertEquals("GAME_FINISHED", wonController.dispatch(PixelBlasterAction.Dispatch("b1")).rejectionCode)
        assertEquals("GAME_FINISHED", lostController.dispatch(PixelBlasterAction.Dispatch("b1")).rejectionCode)
        assertSame(won, wonController.dispatch(PixelBlasterAction.Dispatch("b1")).state)
        assertSame(lost, lostController.dispatch(PixelBlasterAction.Dispatch("b1")).state)
    }

    @Test
    fun `step after terminal outcome returns the same state and no changes`() {
        val won = state(listOf(".."), outcome = Outcome.WON)
        val controller = PixelBlasterMode().create(levelFor(won.copy(outcome = Outcome.RUNNING)), won)
        val result = controller.step()
        assertSame(won, result.state)
        assertTrue(result.changes.isEmpty())
    }
}
