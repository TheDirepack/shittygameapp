package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.levelFor
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.state
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelBlasterRestoreTest {

    private val generator = PixelBlasterGenerator()

    @Test
    fun `restored terminal state keeps its outcome verbatim without re-evaluation`() {
        val level = generator.generate(42L, 0)
        val won = level.initialState.copy(outcome = Outcome.WON)
        val controller = PixelBlasterMode().create(level, won)
        assertEquals(Outcome.WON, controller.state.outcome)
        // Step and dispatch must both be rejected as finished, with no mutation.
        assertTrue(controller.step().changes.isEmpty())
        assertEquals("GAME_FINISHED", controller.dispatch(PixelBlasterAction.Dispatch("blaster-001")).rejectionCode)
        assertEquals(Outcome.WON, controller.state.outcome)
    }

    @Test
    fun `create with no restored state uses the level initial state`() {
        val level = generator.generate(7L, 0)
        val controller = PixelBlasterMode().create(level)
        assertEquals(level.initialState, controller.state)
    }

    @Test
    fun `restored target dimensions must match the level`() {
        val level = generator.generate(7L, 0)
        val wrong = state(listOf("1"), queue = emptyList(), belt = listOf(null))
        assertThrows(IllegalArgumentException::class.java) {
            PixelBlasterMode().create(level, wrong)
        }
    }

    @Test
    fun `a restored mid-game state produces exactly the same future as the original run`() {
        for (seed in 1L..10L) {
            val level = generator.generate(seed, 0)
            val uninterrupted = PixelBlasterMode().create(level)
            val history = mutableListOf(uninterrupted.state)
            while (uninterrupted.state.outcome == Outcome.RUNNING) {
                if (uninterrupted.state.queuedBlasters.isNotEmpty() && uninterrupted.state.belt.any { it == null }) {
                    uninterrupted.dispatch(PixelBlasterAction.Dispatch(uninterrupted.state.queuedBlasters.first().id))
                } else {
                    uninterrupted.step()
                }
                history += uninterrupted.state
            }

            val cutAt = history.size / 2
            val restored = PixelBlasterMode().create(level, history[cutAt])
            while (restored.state.outcome == Outcome.RUNNING) {
                if (restored.state.queuedBlasters.isNotEmpty() && restored.state.belt.any { it == null }) {
                    restored.dispatch(PixelBlasterAction.Dispatch(restored.state.queuedBlasters.first().id))
                } else {
                    restored.step()
                }
            }
            assertEquals("seed $seed diverged after restore", history.last(), restored.state)
            assertEquals(uninterrupted.state, restored.state)
        }
    }

    @Test
    fun `restored LOST state keeps its outcome instead of re-deriving it`() {
        val level = generator.generate(11L, 0)
        // Burn the queue into a dead belt by only stepping a wrong-order craft: use a restored
        // state that is already LOST and confirm the controller does not recompute it.
        val lost = level.initialState.copy(outcome = Outcome.LOST)
        val controller = PixelBlasterMode().create(level, lost)
        assertEquals(Outcome.LOST, controller.state.outcome)
        assertEquals("GAME_FINISHED", controller.dispatch(PixelBlasterAction.Dispatch(level.initialState.queuedBlasters.first().id)).rejectionCode)
        assertTrue(controller.step().changes.isEmpty())
    }

    @Test
    fun `restore preserves exact belt arrangement and queue order including internal state`() {
        val level = generator.generate(99L, 1)
        val controller = PixelBlasterMode().create(level)
        controller.step()
        controller.step()
        val snapshot = controller.state
        val restored = PixelBlasterMode().create(level, snapshot)
        assertSame(snapshot.target, restored.state.target)
        assertEquals(snapshot, restored.state)
    }
}
