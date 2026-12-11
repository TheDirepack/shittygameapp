package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Direct tests of the pure rule functions, covering ring edges the controller tests
 * reach only incidentally (one-slot rings, sparse move order, empty-board wins).
 */
class ParkingLoopRulesTest {

    private fun car(id: String, color: Int) = ParkingLoopCar(id, color)

    private fun port(id: String, color: Int, slot: Int, demand: Int) =
        ParkingLoopPort(id = id, color = color, slot = slot, remainingDemand = demand)

    private fun state(
        slotCount: Int,
        entrances: List<Int>,
        ports: List<ParkingLoopPort>,
        ring: List<ParkingLoopCar?>,
        queue: List<ParkingLoopCar> = emptyList(),
        outcome: Outcome = Outcome.RUNNING,
    ) = ParkingLoopState(
        slotCount = slotCount,
        entrances = entrances,
        ports = ports,
        ring = ring,
        sourceQueue = queue,
        outcome = outcome,
    )

    @Test
    fun `a one-slot ring keeps the car in place and delivers it on the port`() {
        val current = state(
            slotCount = 1,
            entrances = listOf(0),
            ports = listOf(port("p", 1, 0, 1)),
            ring = listOf(car("r1", 1)),
        )
        val ticked = ParkingLoopRules.tick(current)
        assertEquals(
            listOf<ParkingLoopChange>(
                ParkingLoopChange.CarMoved("r1", 0, 0),
                ParkingLoopChange.CarDelivered("r1", 1, "p", 1, 0),
            ),
            ticked.changes,
        )
        assertTrue(ticked.state.ring.all { it == null })
        assertEquals(0, ticked.state.ports.single().remainingDemand)
        assertEquals(1, ticked.state.tick)
        assertEquals(Outcome.WON, ticked.state.outcome)
    }

    @Test
    fun `advance reports sparse moves in ascending from-slot order`() {
        val current = state(
            slotCount = 5,
            entrances = listOf(0),
            ports = listOf(port("p-red", 1, 4, 1), port("p-blue", 2, 0, 1)),
            ring = listOf(null, car("a", 1), null, car("b", 2), null),
        )
        val ticked = ParkingLoopRules.tick(current)
        assertEquals(
            listOf<ParkingLoopChange>(
                ParkingLoopChange.CarMoved("a", 1, 2),
                ParkingLoopChange.CarMoved("b", 3, 4),
            ),
            ticked.changes,
        )
        assertEquals(listOf(null, null, "a", null, "b"), ticked.state.ring.map { it?.id })
        assertEquals(Outcome.RUNNING, ticked.state.outcome)
    }

    @Test
    fun `ticking a fully delivered board wins without any changes`() {
        // A hand-made running state with nothing left anywhere: the next tick wins it.
        val current = state(
            slotCount = 2,
            entrances = listOf(0),
            ports = listOf(port("p", 1, 0, 0)),
            ring = listOf(null, null),
        )
        val ticked = ParkingLoopRules.tick(current)
        assertEquals(emptyList<ParkingLoopChange>(), ticked.changes)
        assertEquals(Outcome.WON, ticked.state.outcome)
        assertEquals(1, ticked.state.tick)
    }

    @Test
    fun `dispatch rules reject in documented order and return the same instance`() {
        val current = state(
            slotCount = 3,
            entrances = listOf(0),
            ports = listOf(port("pa", 1, 0, 1), port("pb", 1, 0, 1), port("pc", 1, 2, 1)),
            ring = listOf(car("r1", 1), null, null),
            queue = listOf(car("r2", 1), car("r3", 1)),
        )
        val notFound = ParkingLoopRules.dispatch(current, ParkingLoopAction.Dispatch("missing", 0))
        assertEquals(false, notFound.accepted)
        assertEquals("CAR_NOT_FOUND", notFound.rejectionCode)
        assertSame(current, notFound.state)

        val notAccessible = ParkingLoopRules.dispatch(current, ParkingLoopAction.Dispatch("r3", 0))
        assertEquals(false, notAccessible.accepted)
        assertEquals("CAR_NOT_ACCESSIBLE", notAccessible.rejectionCode)
        assertSame(current, notAccessible.state)

        val unknownEntrance = ParkingLoopRules.dispatch(current, ParkingLoopAction.Dispatch("r2", 2))
        assertEquals(false, unknownEntrance.accepted)
        assertEquals("ENTRANCE_UNKNOWN", unknownEntrance.rejectionCode)
        assertSame(current, unknownEntrance.state)

        val occupied = ParkingLoopRules.dispatch(current, ParkingLoopAction.Dispatch("r2", 0))
        assertEquals(false, occupied.accepted)
        assertEquals("ENTRANCE_OCCUPIED", occupied.rejectionCode)
        assertSame(current, occupied.state)
    }

    @Test
    fun `access is head of the source queue only`() {
        val current = state(
            slotCount = 2,
            entrances = listOf(0),
            ports = listOf(port("p", 1, 1, 3)),
            ring = listOf(null, null),
            queue = listOf(car("first", 1), car("second", 1), car("third", 1)),
        )
        assertTrue(ParkingLoopAccess.isAccessible(current, "first"))
        assertEquals(false, ParkingLoopAccess.isAccessible(current, "second"))
        assertEquals(false, ParkingLoopAccess.isAccessible(current, "third"))
        assertEquals(false, ParkingLoopAccess.isAccessible(current, "missing"))
    }
}
