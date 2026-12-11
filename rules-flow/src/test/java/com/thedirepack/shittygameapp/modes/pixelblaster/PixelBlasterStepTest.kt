package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.blaster
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.levelFor
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.state
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelBlasterStepTest {

    private fun controllerFor(s: PixelBlasterState) =
        PixelBlasterMode().create(levelFor(s))

    @Test
    fun `step rotates the belt one slot with wrap-around and records BeltAdvanced first`() {
        val s = state(
            listOf("1.1"),
            belt = listOf(blaster("a", 9, 1), null, blaster("c", 9, 1)),
        )
        // color 9 does not exist on the board, so nothing fires; only rotation happens
        val result = controllerFor(s).step()
        assertEquals(listOf(blaster("c", 9, 1), blaster("a", 9, 1), null), result.state.belt)
        assertEquals(PixelBlasterChange.BeltAdvanced, result.changes.first())
        assertTrue(result.changes.none { it is PixelBlasterChange.TargetHit })
    }

    @Test
    fun `rotation carries blasters into other lanes so a blocked blaster fires once its lane matches`() {
        // Single color-1 pixel in lane 1; blaster starts in lane 0. It must wait one rotation.
        val s = state(
            listOf(".1"),
            belt = listOf(blaster("a", 1, 2), null),
        )
        val controller = controllerFor(s)
        val first = controller.step() // rotate: blaster moves to lane 1, then fires
        assertEquals(1, first.changes.filterIsInstance<PixelBlasterChange.TargetHit>().size)
        assertEquals(null, first.state.target.pixels[1])
        assertEquals(1, first.state.belt[1]?.ammo)
    }

    @Test
    fun `a step with no eligible hit still advances the belt and spends no ammo`() {
        val s = state(
            listOf("1.1"),
            belt = listOf(blaster("a", 9, 4), null, blaster("b", 9, 2)),
        )
        val result = controllerFor(s).step()
        assertEquals(listOf(blaster("b", 9, 2), blaster("a", 9, 4), null), result.state.belt)
        assertTrue(result.changes.none { it is PixelBlasterChange.TargetHit })
        assertEquals(4, result.state.belt[1]?.ammo)
        assertEquals(2, result.state.belt[0]?.ammo)
    }

    @Test
    fun `step fires at the topmost exposed matching pixel in the slot lane only`() {
        val s = state(
            listOf("1", "1"),
            belt = listOf(blaster("a", 1, 5)),
        )
        val result = controllerFor(s).step()
        val hit = result.changes.filterIsInstance<PixelBlasterChange.TargetHit>().single()
        assertEquals(GridPosition(0, 0), hit.position)
        assertEquals(4, hit.remainingAmmo)
        assertEquals(null, result.state.target.pixels[0])
        assertEquals(1, result.state.target.pixels[1]!!.value)
    }

    @Test
    fun `no ammo is consumed when no matching exposed pixel exists in the lane`() {
        val s = state(
            listOf("2", "2"),
            belt = listOf(blaster("a", 1, 3)),
        )
        val result = controllerFor(s).step()
        assertEquals(3, result.state.belt[0]?.ammo)
        assertTrue(result.changes.none { it is PixelBlasterChange.TargetHit })
    }

    @Test
    fun `a blaster fires at most once per step even with ammo remaining`() {
        val s = state(
            listOf("1", "1", "1"),
            belt = listOf(blaster("a", 1, 3)),
        )
        val result = controllerFor(s).step()
        assertEquals(1, result.changes.filterIsInstance<PixelBlasterChange.TargetHit>().size)
        assertEquals(2, result.state.belt[0]?.ammo)
    }

    @Test
    fun `exhausted blasters are removed from the belt and report BlasterExhausted`() {
        val s = state(
            listOf("1"),
            belt = listOf(blaster("a", 1, 1)),
        )
        val result = controllerFor(s).step()
        assertEquals(null, result.state.belt[0])
        assertTrue(result.changes.any { it == PixelBlasterChange.BlasterExhausted("a", com.thedirepack.shittygameapp.core.ColorId(1)) })
    }

    @Test
    fun `exposure is recomputed after every hit within a step so a later slot can fire into a newly opened cell`() {
        // lane 0 shot uncovers pixel (1,1) for the lane 1 blaster in the same step
        val rows = listOf(
            "222",
            "112",
            "222",
        )
        // (1,0)=1 is exposed (left edge); (1,1)=1 is enclosed until (1,0) is removed.
        // The belt advances first, so "opens" ends in lane 0 and "follows" in lane 1.
        val s = state(
            rows,
            belt = listOf(blaster("follows", 1, 1), null, blaster("opens", 1, 1)),
        )
        val result = controllerFor(s).step()
        val hits = result.changes.filterIsInstance<PixelBlasterChange.TargetHit>()
        assertEquals(listOf(GridPosition(1, 0), GridPosition(1, 1)), hits.map { it.position })
        assertEquals(null, result.state.target.pixels[1 * 3 + 0])
        assertEquals(null, result.state.target.pixels[1 * 3 + 1])
    }

    @Test
    fun `a pixel is never hit twice in one step`() {
        val rows = listOf(
            "1.1",
            "...",
            "1.1",
        )
        // two lanes can each reach the (0,0)/(0,2) pixels but not the same one twice
        val s = state(
            rows,
            belt = listOf(blaster("lane0", 1, 2), blaster("lane1", 9, 1), blaster("lane2", 1, 2)),
        )
        val result = controllerFor(s).step()
        val positions = result.changes.filterIsInstance<PixelBlasterChange.TargetHit>().map { it.position }
        assertEquals(positions.distinct(), positions)
    }

    @Test
    fun `clearing the last pixel with the last blaster wins immediately`() {
        val s = state(
            listOf("1"),
            queue = emptyList(),
            belt = listOf(blaster("a", 1, 1)),
        )
        val result = controllerFor(s).step()
        assertEquals(Outcome.WON, result.state.outcome)
        assertTrue(result.changes.contains(PixelBlasterChange.OutcomeChanged(Outcome.WON)))
    }

    @Test
    fun `a fired shot that leaves an unwinnable board reports LOST only when nothing can fire and nothing can be dispatched`() {
        // belt holds a color-2 blaster, target holds only color 1 and queue is empty
        val s = state(
            listOf("1"),
            belt = listOf(blaster("a", 2, 1)),
        )
        val result = controllerFor(s).step()
        assertEquals(Outcome.LOST, result.state.outcome)
        assertTrue(result.changes.contains(PixelBlasterChange.OutcomeChanged(Outcome.LOST)))
    }
}
