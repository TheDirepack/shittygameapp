package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * Parking-loop mode entry point: dispatch finite source cars into a circular ring of
 * ordered slots and let synchronous ticks deliver them to matching colored ports until
 * demand and supply are both exhausted.
 *
 * Restore semantics: a supplied [restoredState] is taken exactly as given — its outcome
 * is preserved and never recomputed. The restore is validated against the level so a
 * state from another level or a torn save is rejected loudly instead of corrupting a
 * run:
 *
 * - slot count, entrance set, and the static port layout (id, color, slot) must equal
 *   the level's,
 * - every car still circulating or waiting must belong to the level's car universe with
 *   its original color; delivered cars are intentionally absent,
 * - remaining demand, queue order, ring occupancy, tick, and outcome restore verbatim.
 */
class ParkingLoopMode : GameMode<ParkingLoopState, ParkingLoopAction, ParkingLoopChange> {
    override val id: String = ParkingLoopGenerator.GAME_ID
    override val rulesVersion: Int = RULES_VERSION

    override fun create(
        level: GameLevel<ParkingLoopState, ParkingLoopAction>,
        restoredState: ParkingLoopState?,
    ): ParkingLoopController {
        if (restoredState != null) {
            validateRestored(level, restoredState)
        }
        return ParkingLoopController(level, restoredState)
    }

    private fun validateRestored(
        level: GameLevel<ParkingLoopState, ParkingLoopAction>,
        restored: ParkingLoopState,
    ) {
        val initial = level.initialState
        require(restored.slotCount == initial.slotCount) {
            "restored slot count does not match the level"
        }
        require(restored.entrances.toSet() == initial.entrances.toSet()) {
            "restored entrances do not match the level"
        }
        val expectedPorts = initial.ports.associateBy { it.id }
        val restoredPorts = restored.ports.associateBy { it.id }
        require(restoredPorts.keys == expectedPorts.keys) {
            "restored port set does not match the level"
        }
        for ((portId, port) in restoredPorts) {
            val expected = expectedPorts.getValue(portId)
            require(port.color == expected.color && port.slot == expected.slot) {
                "restored port $portId does not match the level definition"
            }
        }
        val universe = (initial.ring.filterNotNull() + initial.sourceQueue).associateBy { it.id }
        for (car in restored.ring.filterNotNull() + restored.sourceQueue) {
            require(universe[car.id] == car) {
                "restored car ${car.id} does not match the level definition"
            }
        }
    }

    companion object {
        const val RULES_VERSION: Int = 1
    }
}
