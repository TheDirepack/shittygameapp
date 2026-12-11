package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.blaster
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.state
import org.junit.Assert.assertEquals
import org.junit.Test

class PixelBlasterOutcomeTest {

    @Test
    fun `empty target with a nonempty queue is not a win yet`() {
        val s = state(listOf(".."), queue = listOf(blaster("q", 1, 1)))
        assertEquals(Outcome.RUNNING, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `empty target with an idle blaster still on the belt is a loss`() {
        // Unreachable in legal play (ammo conservation means clearing the board empties every blaster),
        // but the rule is defined: nothing can fire and nothing can be dispatched, so it is not a win.
        val s = state(listOf(".."), belt = listOf(blaster("a", 1, 1), null))
        assertEquals(Outcome.LOST, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `empty target with empty queue and belt is a win`() {
        val s = state(listOf(".."))
        assertEquals(Outcome.WON, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `loss when no dispatch is possible and nothing on the belt can fire`() {
        val s = state(listOf("1."), queue = emptyList(), belt = listOf(blaster("a", 2, 2), null))
        assertEquals(Outcome.LOST, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `loss when the belt is full of blasters that cannot fire and the queue is non-empty`() {
        val s = state(
            listOf("11"),
            queue = listOf(blaster("q", 1, 1)),
            belt = listOf(blaster("a", 2, 1), blaster("b", 2, 1)),
        )
        assertEquals(Outcome.LOST, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `running while a legal dispatch exists even if nothing can fire`() {
        val s = state(
            listOf("11"),
            queue = listOf(blaster("q", 2, 1)),
            belt = listOf(blaster("a", 2, 1), null),
        )
        assertEquals(Outcome.RUNNING, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `running while a belt blaster can fire even with an empty queue`() {
        val s = state(
            listOf("1"),
            queue = emptyList(),
            belt = listOf(blaster("a", 1, 1)),
        )
        assertEquals(Outcome.RUNNING, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `loss when queue is empty belt is empty but target is not cleared`() {
        val s = state(listOf("11", "11"), queue = emptyList(), belt = listOf(null, null))
        assertEquals(Outcome.LOST, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `full belt that can still fire is not a loss`() {
        val s = state(
            listOf("11"),
            queue = listOf(blaster("q", 1, 1)),
            belt = listOf(blaster("a", 1, 1), blaster("b", 1, 1)),
        )
        assertEquals(Outcome.RUNNING, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `a blaster whose matching pixel is only in another lane is still able to work`() {
        // The color-1 pixel sits in lane 1, but the blaster sits in lane 0. The belt rotates,
        // so the blaster must be treated as able to work, not as a loss.
        val s = state(
            listOf(".1"),
            queue = emptyList(),
            belt = listOf(blaster("a", 1, 2), null),
        )
        assertEquals(Outcome.RUNNING, PixelBlasterOutcome.evaluate(s))
    }

    @Test
    fun `win takes precedence over loss when the last hit empties the board`() {
        // One pixel, one blaster with exactly one ammo, nothing queued: the final hit wins,
        // even though "nothing can fire and nothing can be dispatched" would otherwise hold.
        val s = state(listOf("1"), belt = listOf(blaster("a", 1, 1)))
        assertEquals(Outcome.RUNNING, PixelBlasterOutcome.evaluate(s))
        val controller = PixelBlasterMode().create(
            PixelBlasterTestSupport.levelFor(s),
        )
        val result = controller.step()
        assertEquals(Outcome.WON, result.state.outcome)
    }
}
