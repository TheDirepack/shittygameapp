package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.transport.SynchronousTransportMechanic
import com.thedirepack.shittygameapp.mechanics.transport.TransportItem
import com.thedirepack.shittygameapp.mechanics.transport.TransportPath
import com.thedirepack.shittygameapp.mechanics.transport.TransportState

/**
 * Pure parking-loop rules: dispatch, the synchronous tick, and outcome evaluation.
 * All functions are total over valid states, deterministic, and side-effect free; the
 * controller applies their results. Terminal states are the controller's concern: it
 * checks [Outcome.RUNNING] before delegating, so these functions assume a live game.
 *
 * Composition: the synchronous advance runs through the shared
 * [SynchronousTransportMechanic]; named-entrance dispatch, receiver matching, port
 * order, and the win rule stay here as game policy (the shared slot-dispatch mechanic's
 * first-free-slot assignment does not apply to a player-chosen entrance).
 */
internal object ParkingLoopRules {

    /** Canonical shared movement policy; parking_loop only supplies the ring path. */
    private val TRANSPORT = SynchronousTransportMechanic()

    /**
     * Validates and applies a dispatch. Rejection order: CAR_NOT_FOUND,
     * CAR_NOT_ACCESSIBLE (access predicate), ENTRANCE_UNKNOWN, ENTRANCE_OCCUPIED.
     * Rejections return the input state unchanged.
     *
     * An accepted dispatch moves the car from the source queue onto the free entrance
     * slot and nothing else: it never ticks the clock, never resolves ports, and never
     * changes the outcome — only [tick] does that. Single-slot placement is a game
     * policy, not a shared mechanic: destinations are chosen by the player.
     */
    fun dispatch(
        state: ParkingLoopState,
        action: ParkingLoopAction.Dispatch,
    ): GameActionResult<ParkingLoopState> {
        val car = state.sourceQueue.firstOrNull { it.id == action.carId }
            ?: return rejected(state, ParkingLoopRejection.CAR_NOT_FOUND)
        if (!ParkingLoopAccess.isAccessible(state, action.carId)) {
            return rejected(state, ParkingLoopRejection.CAR_NOT_ACCESSIBLE)
        }
        if (!state.isEntrance(action.entranceSlot)) {
            return rejected(state, ParkingLoopRejection.ENTRANCE_UNKNOWN)
        }
        if (state.occupantAt(action.entranceSlot) != null) {
            return rejected(state, ParkingLoopRejection.ENTRANCE_OCCUPIED)
        }
        val ring = state.ring.toMutableList()
        ring[action.entranceSlot] = car
        val queue = state.sourceQueue.filterNot { it.id == action.carId }
        val next = state.copy(ring = ring, sourceQueue = queue)
        return GameActionResult(accepted = true, state = next)
    }

    /**
     * One synchronous tick: every car advances one slot (full rings included), then the
     * ports consume matching cars in stable port order. The clock always advances on a
     * running tick, even when the ring is empty. The result state is a fresh instance
     * whose outcome is re-evaluated; LOST is never produced.
     */
    fun tick(state: ParkingLoopState): GameStepResult<ParkingLoopState, ParkingLoopChange> {
        val (moved, moves) = advance(state.ring)
        val (ring, ports, deliveries) = resolveDeliveries(moved, state.ports)
        val next = state.copy(
            ring = ring,
            ports = ports,
            tick = state.tick + 1,
            outcome = evaluateOutcome(ring, ports, state.sourceQueue),
        )
        return GameStepResult(next, moves + deliveries)
    }

    /**
     * Synchronous advance delegated to the canonical transport mechanic: the ring is a
     * looped [TransportPath] with one [TransportItem] per occupied slot, ordered by slot,
     * so the mechanic's change order is ascending from-slot order and its full-ring
     * rotation never duplicates or collides. A one-slot ring yields a self-move from slot
     * 0 to slot 0, exactly as the loop path dictates.
     */
    internal fun advance(
        ring: List<ParkingLoopCar?>,
    ): Pair<List<ParkingLoopCar?>, List<ParkingLoopChange.CarMoved>> {
        val items = ring.mapIndexedNotNull { slot, car ->
            car?.let { TransportItem(id = it.id, payload = it, position = slot) }
        }
        val result = TRANSPORT.advance(
            TransportState(path = TransportPath(slotCount = ring.size, loop = true), items = items),
        )
        check(result.changes.size == items.size) { "transport refused the synchronous ring advance" }
        val moved = MutableList<ParkingLoopCar?>(ring.size) { null }
        for (item in result.state.items) moved[item.position] = item.payload
        val moves = result.changes.map {
            ParkingLoopChange.CarMoved(it.itemId, it.fromPosition, it.toPosition)
        }
        return moved.toList() to moves
    }

    /**
     * Resolves consumption after the advance, in stable port list order: the first port
     * whose slot holds a matching car with remaining demand consumes it. The car is
     * removed immediately, so no car is ever consumed twice in one tick — a second port
     * on the same slot sees the slot empty. A car placed by dispatch is first evaluated
     * after its next advance, when it arrives somewhere by movement.
     */
    internal fun resolveDeliveries(
        ring: List<ParkingLoopCar?>,
        ports: List<ParkingLoopPort>,
    ): Triple<List<ParkingLoopCar?>, List<ParkingLoopPort>, List<ParkingLoopChange.CarDelivered>> {
        val slots = ring.toMutableList()
        val resolvedPorts = ports.toMutableList()
        val deliveries = mutableListOf<ParkingLoopChange.CarDelivered>()
        for ((index, port) in ports.withIndex()) {
            if (port.remainingDemand <= 0) continue
            val car = slots[port.slot] ?: continue
            if (car.color != port.color) continue
            slots[port.slot] = null
            resolvedPorts[index] = port.copy(remainingDemand = port.remainingDemand - 1)
            deliveries += ParkingLoopChange.CarDelivered(car.id, car.color, port.id, port.color, port.slot)
        }
        return Triple(slots.toList(), resolvedPorts.toList(), deliveries)
    }

    /**
     * WON exactly when every port demand is exhausted and no car remains on the ring or
     * in the queue; per-color conservation ties the two together. RUNNING otherwise;
     * there is no loss condition, so LOST is never returned and full circulation alone
     * never ends the game.
     */
    internal fun evaluateOutcome(
        ring: List<ParkingLoopCar?>,
        ports: List<ParkingLoopPort>,
        sourceQueue: List<ParkingLoopCar>,
    ): Outcome {
        val demandLeft = ports.any { it.remainingDemand > 0 }
        val carsLeft = ring.any { it != null } || sourceQueue.isNotEmpty()
        return if (demandLeft || carsLeft) Outcome.RUNNING else Outcome.WON
    }

    private fun rejected(
        state: ParkingLoopState,
        reason: ParkingLoopRejection,
    ): GameActionResult<ParkingLoopState> =
        GameActionResult(accepted = false, state = state, rejectionCode = reason.name)
}
