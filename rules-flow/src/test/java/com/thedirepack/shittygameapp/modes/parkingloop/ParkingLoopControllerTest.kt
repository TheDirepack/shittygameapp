package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ParkingLoopControllerTest {

    private val red = 1
    private val blue = 2

    private fun car(id: String, color: Int) = ParkingLoopCar(id, color)

    private fun port(id: String, color: Int, slot: Int, demand: Int) =
        ParkingLoopPort(id = id, color = color, slot = slot, remainingDemand = demand)

    private fun state(
        slotCount: Int = 6,
        entrances: List<Int> = listOf(0, 3),
        ports: List<ParkingLoopPort>,
        ring: List<ParkingLoopCar?> = List(slotCount) { null },
        queue: List<ParkingLoopCar> = emptyList(),
        tick: Int = 0,
        outcome: Outcome = Outcome.RUNNING,
    ) = ParkingLoopState(
        slotCount = slotCount,
        entrances = entrances,
        ports = ports,
        ring = ring,
        sourceQueue = queue,
        tick = tick,
        outcome = outcome,
    )

    private fun level(initial: ParkingLoopState): GameLevel<ParkingLoopState, ParkingLoopAction> =
        GameLevel(
            gameId = "parking_loop",
            rulesVersion = 1,
            generatorId = "parking_loop",
            generatorVersion = 1,
            seed = 42L,
            levelIndex = 0,
            initialState = initial,
            witness = emptyList(),
        )

    private fun controller(initial: ParkingLoopState): ParkingLoopController =
        ParkingLoopMode().create(level(initial), null)

    private fun assertThrowsIllegalArgument(block: () -> Unit) {
        try {
            block()
            fail("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `mode exposes stable identity and rules version`() {
        val mode = ParkingLoopMode()
        assertEquals("parking_loop", mode.id)
        assertEquals(1, mode.rulesVersion)
    }

    @Test
    fun `dispatch moves the accessible head car into the free entrance`() {
        val controller = controller(
            state(
                ports = listOf(port("p1", red, 5, 2)),
                queue = listOf(car("r1", red), car("r2", red)),
            ),
        )
        val result = controller.dispatch(ParkingLoopAction.Dispatch("r1", entranceSlot = 3))
        assertTrue(result.accepted)
        assertEquals("r1", result.state.ring[3]?.id)
        assertEquals(listOf("r2"), result.state.sourceQueue.map { it.id })
        // A dispatch never ticks and never resolves ports; only step does.
        assertEquals(0, result.state.tick)
        assertEquals(Outcome.RUNNING, result.state.outcome)
        assertTrue(result.state.ring.withIndex().all { (slot, occupant) -> slot == 3 || occupant == null })
    }

    @Test
    fun `dispatch rejects a car that is not at the head of the queue without mutation`() {
        val controller = controller(
            state(
                ports = listOf(port("p1", red, 5, 2)),
                queue = listOf(car("r1", red), car("r2", red)),
            ),
        )
        val before = controller.state
        val result = controller.dispatch(ParkingLoopAction.Dispatch("r2", entranceSlot = 0))
        assertEquals(false, result.accepted)
        assertEquals("CAR_NOT_ACCESSIBLE", result.rejectionCode)
        assertSame(before, result.state)
        assertSame(before, controller.state)
    }

    @Test
    fun `dispatch rejects an unknown car without mutation`() {
        val controller = controller(
            state(
                ports = listOf(port("p1", red, 5, 2)),
                queue = listOf(car("r1", red), car("r2", red)),
            ),
        )
        val before = controller.state
        val result = controller.dispatch(ParkingLoopAction.Dispatch("missing", entranceSlot = 0))
        assertEquals(false, result.accepted)
        assertEquals("CAR_NOT_FOUND", result.rejectionCode)
        assertSame(before, result.state)
        assertSame(before, controller.state)
    }

    @Test
    fun `dispatch rejects a slot that is not a declared entrance`() {
        val controller = controller(
            state(
                ports = listOf(port("p1", red, 5, 2)),
                queue = listOf(car("r1", red), car("r2", red)),
            ),
        )
        val before = controller.state
        for (slot in listOf(-1, 1, 2, 4, 5, 99)) {
            val result = controller.dispatch(ParkingLoopAction.Dispatch("r1", entranceSlot = slot))
            assertEquals("entrance slot $slot", false, result.accepted)
            assertEquals("entrance slot $slot", "ENTRANCE_UNKNOWN", result.rejectionCode)
            assertSame(before, result.state)
        }
    }

    @Test
    fun `dispatch rejects an occupied entrance without mutation`() {
        val controller = controller(
            state(
                ports = listOf(port("p1", red, 5, 2)),
                ring = listOf(car("r1", red), null, null, null, null, null),
                queue = listOf(car("r2", red)),
            ),
        )
        val before = controller.state
        val result = controller.dispatch(ParkingLoopAction.Dispatch("r2", entranceSlot = 0))
        assertEquals(false, result.accepted)
        assertEquals("ENTRANCE_OCCUPIED", result.rejectionCode)
        assertSame(before, result.state)
        assertSame(before, controller.state)
    }

    @Test
    fun `rejection precedence follows the documented order`() {
        val controller = controller(
            state(
                ports = listOf(port("p1", red, 5, 3)),
                ring = listOf(car("r1", red), null, null, null, null, null),
                queue = listOf(car("r2", red), car("r3", red)),
            ),
        )
        // Terminal beats every other check.
        val won = state(ports = listOf(port("p1", red, 5, 0)), outcome = Outcome.WON)
        val terminal = ParkingLoopMode().create(level(won.copy(outcome = Outcome.RUNNING)), won)
        assertEquals(
            "GAME_FINISHED",
            terminal.dispatch(ParkingLoopAction.Dispatch("missing", entranceSlot = 99)).rejectionCode,
        )
        // Car checks beat entrance checks.
        assertEquals(
            "CAR_NOT_FOUND",
            controller.dispatch(ParkingLoopAction.Dispatch("missing", entranceSlot = 99)).rejectionCode,
        )
        assertEquals(
            "CAR_NOT_ACCESSIBLE",
            controller.dispatch(ParkingLoopAction.Dispatch("r3", entranceSlot = 99)).rejectionCode,
        )
        // Entrance checks come last.
        assertEquals(
            "ENTRANCE_UNKNOWN",
            controller.dispatch(ParkingLoopAction.Dispatch("r2", entranceSlot = 1)).rejectionCode,
        )
        assertEquals(
            "ENTRANCE_OCCUPIED",
            controller.dispatch(ParkingLoopAction.Dispatch("r2", entranceSlot = 0)).rejectionCode,
        )
    }

    @Test
    fun `terminal states reject dispatch and steps without mutation`() {
        val won = state(
            slotCount = 4,
            entrances = listOf(0),
            ports = listOf(port("p1", red, 2, 0)),
            outcome = Outcome.WON,
        )
        val controller = ParkingLoopMode().create(level(won.copy(outcome = Outcome.RUNNING)), won)
        assertSame(won, controller.state)
        val result = controller.dispatch(ParkingLoopAction.Dispatch("missing", entranceSlot = 0))
        assertEquals(false, result.accepted)
        assertEquals("GAME_FINISHED", result.rejectionCode)
        assertSame(won, result.state)
        val stepped = controller.step()
        assertSame(won, stepped.state)
        assertEquals(emptyList<ParkingLoopChange>(), stepped.changes)
        assertEquals(0, controller.state.tick)
    }

    @Test
    fun `a full ring advances synchronously including wrap-around`() {
        val controller = controller(
            state(
                slotCount = 4,
                entrances = listOf(0, 1),
                ports = listOf(port("p-red", red, 2, 2), port("p-blue", blue, 1, 2)),
                ring = listOf(car("c0", red), car("c1", blue), car("c2", red), car("c3", blue)),
            ),
        )
        val step = controller.step()
        assertEquals(
            listOf<ParkingLoopChange>(
                ParkingLoopChange.CarMoved("c0", 0, 1),
                ParkingLoopChange.CarMoved("c1", 1, 2),
                ParkingLoopChange.CarMoved("c2", 2, 3),
                ParkingLoopChange.CarMoved("c3", 3, 0),
            ),
            step.changes,
        )
        assertEquals(listOf("c3", "c0", "c1", "c2"), step.state.ring.map { it?.id })
        assertEquals(1, step.state.tick)
        assertEquals(Outcome.RUNNING, step.state.outcome)
        // No port met a matching car, so demand is untouched.
        assertEquals(2, step.state.ports.first { it.id == "p-red" }.remainingDemand)
        assertEquals(2, step.state.ports.first { it.id == "p-blue" }.remainingDemand)
    }

    @Test
    fun `same-slot ports consume in stable list order across ticks`() {
        val controller = controller(
            state(
                slotCount = 3,
                entrances = listOf(0),
                ports = listOf(port("pa", red, 0, 1), port("pb", red, 0, 1)),
                queue = listOf(car("k1", red), car("k2", red)),
            ),
        )
        val deliveries = mutableListOf<ParkingLoopChange.CarDelivered>()

        assertTrue(controller.dispatch(ParkingLoopAction.Dispatch("k1", 0)).accepted)
        controller.step() // k1: 0 -> 1
        assertTrue(controller.dispatch(ParkingLoopAction.Dispatch("k2", 0)).accepted)
        controller.step() // k2: 0 -> 1, k1: 1 -> 2
        val third = controller.step() // k1 arrives at slot 0: pa consumes it, pb sees the slot empty
        deliveries += third.changes.filterIsInstance<ParkingLoopChange.CarDelivered>()
        assertEquals(Outcome.RUNNING, third.state.outcome)
        val fourth = controller.step() // k2 arrives at slot 0: pa is exhausted, pb consumes it
        deliveries += fourth.changes.filterIsInstance<ParkingLoopChange.CarDelivered>()

        assertEquals(
            listOf(
                ParkingLoopChange.CarDelivered("k1", red, "pa", red, 0),
                ParkingLoopChange.CarDelivered("k2", red, "pb", red, 0),
            ),
            deliveries,
        )
        assertEquals(Outcome.WON, fourth.state.outcome)
        assertEquals(listOf("pa" to 0, "pb" to 0), fourth.state.ports.map { it.id to it.remainingDemand })
    }

    @Test
    fun `two ports consume their cars in the same tick in stable port order`() {
        val controller = controller(
            state(
                slotCount = 4,
                entrances = listOf(1),
                // Deliberately not in slot order: port list order, not slot order, resolves ties.
                ports = listOf(port("p-red", red, 2, 1), port("p-blue", blue, 0, 1)),
                ring = listOf(null, car("r1", red), null, car("b1", blue)),
            ),
        )
        val step = controller.step()
        // Moves first (ascending from-slot), then deliveries in port list order.
        assertEquals(
            listOf<ParkingLoopChange>(
                ParkingLoopChange.CarMoved("r1", 1, 2),
                ParkingLoopChange.CarMoved("b1", 3, 0),
                ParkingLoopChange.CarDelivered("r1", red, "p-red", red, 2),
                ParkingLoopChange.CarDelivered("b1", blue, "p-blue", blue, 0),
            ),
            step.changes,
        )
        assertEquals(Outcome.WON, step.state.outcome)
    }

    @Test
    fun `wrong-color arrivals are never consumed but the right port delivers later`() {
        val controller = controller(
            state(
                slotCount = 4,
                entrances = listOf(0, 2),
                ports = listOf(port("p-blue", blue, 1, 1), port("p-red", red, 3, 1)),
                ring = listOf(car("r1", red), null, car("b1", blue), null),
            ),
        )
        val first = controller.step() // r1 arrives at the blue port, b1 at the red port
        assertTrue(first.changes.all { it is ParkingLoopChange.CarMoved })
        assertEquals(Outcome.RUNNING, first.state.outcome)
        assertEquals(1, first.state.ports.first { it.id == "p-blue" }.remainingDemand)
        assertEquals(1, first.state.ports.first { it.id == "p-red" }.remainingDemand)

        controller.step() // both cars keep circulating past the wrong ports
        val third = controller.step() // r1 reaches p-red, b1 reaches p-blue
        assertEquals(Outcome.WON, third.state.outcome)
        val deliveries = third.changes.filterIsInstance<ParkingLoopChange.CarDelivered>()
        assertEquals(listOf("p-blue", "p-red"), deliveries.map { it.portId })
        assertEquals(listOf("b1", "r1"), deliveries.map { it.carId })
    }

    @Test
    fun `a car dispatched onto a port slot is only evaluated after its first advance`() {
        val controller = controller(
            state(
                slotCount = 4,
                entrances = listOf(0),
                ports = listOf(port("p1", red, 0, 1)),
                queue = listOf(car("r1", red)),
            ),
        )
        val dispatched = controller.dispatch(ParkingLoopAction.Dispatch("r1", 0))
        assertTrue(dispatched.accepted)
        assertEquals("r1", dispatched.state.ring[0]?.id)
        // Sitting on the port right after dispatch is not a delivery.
        assertEquals(Outcome.RUNNING, dispatched.state.outcome)
        for (expectedTick in 1..3) {
            val stepped = controller.step()
            assertEquals(expectedTick, stepped.state.tick)
            assertTrue(
                "no delivery before the car returns, tick $expectedTick",
                stepped.changes.none { it is ParkingLoopChange.CarDelivered },
            )
            assertNotEquals(Outcome.LOST, stepped.state.outcome)
            assertEquals(Outcome.RUNNING, stepped.state.outcome)
        }
        val final = controller.step() // r1 wraps 3 -> 0 onto its port
        assertEquals(
            listOf(ParkingLoopChange.CarDelivered("r1", red, "p1", red, 0)),
            final.changes.filterIsInstance<ParkingLoopChange.CarDelivered>(),
        )
        assertEquals(Outcome.WON, final.state.outcome)
        assertEquals(4, final.state.tick)
    }

    @Test
    fun `full circulation alone is not a loss`() {
        val controller = controller(
            state(
                slotCount = 4,
                entrances = listOf(0),
                ports = listOf(port("p1", red, 0, 1)),
                queue = listOf(car("r1", red)),
            ),
        )
        assertTrue(controller.dispatch(ParkingLoopAction.Dispatch("r1", 0)).accepted)
        // The car circulates the full ring; every intermediate tick stays RUNNING.
        repeat(3) {
            val stepped = controller.step()
            assertEquals(Outcome.RUNNING, stepped.state.outcome)
        }
        assertEquals(Outcome.WON, controller.step().state.outcome)
    }

    @Test
    fun `an empty ring tick changes nothing but the clock`() {
        val controller = controller(
            state(ports = listOf(port("p1", red, 5, 1)), queue = listOf(car("r1", red))),
        )
        val stepped = controller.step()
        assertEquals(emptyList<ParkingLoopChange>(), stepped.changes)
        assertEquals(1, stepped.state.tick)
        assertEquals(Outcome.RUNNING, stepped.state.outcome)
        assertTrue(stepped.state.ring.all { it == null })
    }

    @Test
    fun `accepted actions never mutate the previous state`() {
        val initial = state(
            ports = listOf(port("p1", red, 5, 2)),
            queue = listOf(car("r1", red), car("r2", red)),
        )
        val controller = controller(initial)
        val before = controller.state
        assertTrue(controller.dispatch(ParkingLoopAction.Dispatch("r1", 3)).accepted)
        assertTrue(before.ring.all { it == null })
        assertEquals(listOf("r1", "r2"), before.sourceQueue.map { it.id })
        assertTrue(initial.ring.all { it == null })
        assertEquals(listOf("r1", "r2"), initial.sourceQueue.map { it.id })
    }

    @Test
    fun `restore continues an in-progress game exactly`() {
        val initial = state(
            slotCount = 3,
            entrances = listOf(0),
            ports = listOf(port("pa", red, 0, 1), port("pb", red, 0, 1)),
            queue = listOf(car("k1", red), car("k2", red)),
        )
        val lvl = level(initial)
        val original = ParkingLoopMode().create(lvl, null)
        assertTrue(original.dispatch(ParkingLoopAction.Dispatch("k1", 0)).accepted)
        original.step()
        assertTrue(original.dispatch(ParkingLoopAction.Dispatch("k2", 0)).accepted)
        val snapshot = original.state

        repeat(3) { original.step() }
        assertEquals(Outcome.WON, original.state.outcome)

        val restored = ParkingLoopMode().create(lvl, snapshot)
        assertSame(snapshot, restored.state)
        repeat(3) { restored.step() }
        assertEquals(original.state, restored.state)
        assertEquals(Outcome.WON, restored.state.outcome)
        assertEquals(original.state.tick, restored.state.tick)
    }

    @Test
    fun `restore preserves a won state verbatim without recomputing it`() {
        val won = state(
            slotCount = 4,
            entrances = listOf(0),
            ports = listOf(port("p1", red, 2, 0)),
            outcome = Outcome.WON,
        )
        val controller = ParkingLoopMode().create(level(won.copy(outcome = Outcome.RUNNING)), won)
        assertSame(won, controller.state)
        assertEquals(Outcome.WON, controller.state.outcome)
        val result = controller.dispatch(ParkingLoopAction.Dispatch("anything", entranceSlot = 0))
        assertEquals(false, result.accepted)
        assertEquals("GAME_FINISHED", result.rejectionCode)
    }

    @Test
    fun `restore rejects states that do not belong to the level`() {
        val initial = state(
            ports = listOf(port("p1", red, 5, 2)),
            queue = listOf(car("r1", red), car("r2", red)),
        )
        val lvl = level(initial)

        val otherSlotCount = state(
            slotCount = 4,
            entrances = listOf(0),
            ports = listOf(port("p1", red, 2, 2)),
            queue = listOf(car("r1", red), car("r2", red)),
        )
        assertThrowsIllegalArgument { ParkingLoopMode().create(lvl, otherSlotCount) }

        val otherEntrances = state(
            entrances = listOf(0, 1),
            ports = listOf(port("p1", red, 5, 2)),
            queue = listOf(car("r1", red), car("r2", red)),
        )
        assertThrowsIllegalArgument { ParkingLoopMode().create(lvl, otherEntrances) }

        val otherPorts = state(
            ports = listOf(port("p1", red, 4, 2)),
            queue = listOf(car("r1", red), car("r2", red)),
        )
        assertThrowsIllegalArgument { ParkingLoopMode().create(lvl, otherPorts) }

        val foreignCar = state(
            ports = listOf(port("p1", red, 5, 1)),
            queue = listOf(car("hacked", red)),
        )
        assertThrowsIllegalArgument { ParkingLoopMode().create(lvl, foreignCar) }

        // A state with matching statics but advanced dynamics restores fine.
        val valid = state(
            ports = listOf(port("p1", red, 5, 2)),
            ring = listOf(car("r1", red), null, null, null, null, null),
            queue = listOf(car("r2", red)),
            tick = 3,
        )
        val restored = ParkingLoopMode().create(lvl, valid)
        assertSame(valid, restored.state)
        assertEquals(3, restored.state.tick)
    }

    @Test
    fun `states reject configurations that break conservation or uniqueness`() {
        // Demand exceeds supply for the red color.
        assertThrowsIllegalArgument {
            state(ports = listOf(port("p1", red, 5, 3)), queue = listOf(car("r1", red), car("r2", red)))
        }
        // A car color with no port at all can never be delivered.
        assertThrowsIllegalArgument {
            state(ports = listOf(port("p1", red, 5, 1)), queue = listOf(car("r1", red), car("x", blue)))
        }
        // Duplicate ring car ids.
        assertThrowsIllegalArgument {
            state(
                ports = listOf(port("p1", red, 5, 2)),
                ring = listOf(car("r1", red), null, car("r1", red), null, null, null),
            )
        }
        // The same car cannot circulate and wait at the same time.
        assertThrowsIllegalArgument {
            state(
                ports = listOf(port("p1", red, 5, 2)),
                ring = listOf(car("r1", red), null, null, null, null, null),
                queue = listOf(car("r1", red)),
            )
        }
        // Duplicate port ids.
        assertThrowsIllegalArgument {
            state(
                ports = listOf(port("p1", red, 5, 1), port("p1", red, 4, 1)),
                queue = listOf(car("r1", red), car("r2", red)),
            )
        }
        // Port slot out of range.
        assertThrowsIllegalArgument {
            state(ports = listOf(port("p1", red, 6, 2)), queue = listOf(car("r1", red), car("r2", red)))
        }
        // Entrance slots must be distinct and in range.
        assertThrowsIllegalArgument {
            state(entrances = listOf(0, 0), ports = listOf(port("p1", red, 5, 2)), queue = listOf(car("r1", red), car("r2", red)))
        }
        assertThrowsIllegalArgument {
            state(entrances = listOf(0, 6), ports = listOf(port("p1", red, 5, 2)), queue = listOf(car("r1", red), car("r2", red)))
        }
        // Ring size must match the slot count.
        assertThrowsIllegalArgument {
            state(
                slotCount = 4,
                entrances = listOf(0),
                ports = listOf(port("p1", red, 2, 2)),
                ring = List(6) { null },
                queue = listOf(car("r1", red), car("r2", red)),
            )
        }
        // Colors are positive palette ids.
        assertThrowsIllegalArgument { car("r1", 0) }
        assertThrowsIllegalArgument { port("p1", red, 5, -1) }
    }
}
