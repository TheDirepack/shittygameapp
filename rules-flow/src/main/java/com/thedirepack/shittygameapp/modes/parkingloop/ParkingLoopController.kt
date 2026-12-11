package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Controller for parking_loop.
 *
 * Rejection order for [dispatch]: GAME_FINISHED → CAR_NOT_FOUND → CAR_NOT_ACCESSIBLE →
 * ENTRANCE_UNKNOWN → ENTRANCE_OCCUPIED. Rejected actions never mutate state.
 *
 * An accepted dispatch relocates the accessible source car onto the free entrance slot
 * and does nothing else. [step] is the game's tick: it advances every circulating car
 * one slot synchronously (wrap-around and full rings included), then lets ports consume
 * matching cars in stable port order, then re-evaluates the outcome. There is no loss
 * condition; the game is WON once every car has been delivered and all demand is
 * exhausted, and full circulation alone never ends the game.
 *
 * Restored states are taken verbatim; their outcome is preserved, never recomputed.
 */
class ParkingLoopController(
    override val level: GameLevel<ParkingLoopState, ParkingLoopAction>,
    restoredState: ParkingLoopState? = null,
) : GameController<ParkingLoopState, ParkingLoopAction, ParkingLoopChange> {

    private var currentState: ParkingLoopState = restoredState ?: level.initialState

    override val state: ParkingLoopState
        get() = currentState

    override fun dispatch(action: ParkingLoopAction): GameActionResult<ParkingLoopState> {
        val current = currentState
        if (current.outcome != Outcome.RUNNING) {
            return rejected(current, ParkingLoopRejection.GAME_FINISHED)
        }
        return when (action) {
            is ParkingLoopAction.Dispatch -> {
                val result = ParkingLoopRules.dispatch(current, action)
                if (result.accepted) {
                    currentState = result.state
                }
                result
            }
        }
    }

    override fun step(): GameStepResult<ParkingLoopState, ParkingLoopChange> {
        val current = currentState
        // Terminal states halt automatic work: no clock advance, no changes, no mutation.
        if (current.outcome != Outcome.RUNNING) {
            return GameStepResult(current, emptyList())
        }
        val result = ParkingLoopRules.tick(current)
        currentState = result.state
        return result
    }

    private fun rejected(
        state: ParkingLoopState,
        reason: ParkingLoopRejection,
    ): GameActionResult<ParkingLoopState> =
        GameActionResult(accepted = false, state = state, rejectionCode = reason.name)
}
