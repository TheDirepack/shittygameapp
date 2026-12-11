package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Controller for cargo_sort: cargo rotates through a loop while receivers stay fixed.
 *
 * Rejection order for [dispatch]: GAME_FINISHED, then the release decision codes from
 * [CargoSortRules.decideRelease] (UNKNOWN_SOURCE, EMPTY_SOURCE, RECEIVER_SLOT_BLOCKED,
 * ENTRANCE_BLOCKED). Rejected actions never mutate state; accepted releases are atomic.
 *
 * [step] advances one tick of automatic work through [CargoSortRules.advance] and is a
 * no-op on terminal states. There is no lose condition: a full but moving loop is not a
 * failure, and outcome is WON exactly when the last needed box is delivered.
 *
 * Restored states are taken verbatim — including outcome and tick, which are never
 * recomputed — after a structural check that they belong to this level (same loop size,
 * batch cap, source entrances, and receiver layout).
 */
class CargoSortController(
    override val level: GameLevel<CargoSortState, CargoSortAction>,
    restoredState: CargoSortState? = null,
) : GameController<CargoSortState, CargoSortAction, CargoSortChange> {

    private var currentState: CargoSortState

    init {
        val initial = level.initialState
        currentState = if (restoredState == null) {
            initial
        } else {
            requireMatchesLevel(initial, restoredState)
            restoredState
        }
    }

    override val state: CargoSortState
        get() = currentState

    override fun dispatch(action: CargoSortAction): GameActionResult<CargoSortState> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return rejected(s, CargoSortRejection.GAME_FINISHED)
        }
        return when (action) {
            is CargoSortAction.Release -> dispatchRelease(s, action)
        }
    }

    override fun step(): GameStepResult<CargoSortState, CargoSortChange> {
        val (next, changes) = CargoSortRules.advance(currentState)
        currentState = next
        return GameStepResult(next, changes)
    }

    private fun dispatchRelease(
        s: CargoSortState,
        action: CargoSortAction.Release,
    ): GameActionResult<CargoSortState> =
        when (val decision = CargoSortRules.decideRelease(s, action.sourceId)) {
            is CargoSortRules.ReleaseDecision.Blocked -> rejected(s, decision.code)
            is CargoSortRules.ReleaseDecision.Ready -> {
                currentState = CargoSortRules.applyRelease(s, decision)
                GameActionResult(accepted = true, state = currentState, rejectionCode = null)
            }
        }

    private fun rejected(
        s: CargoSortState,
        code: String,
    ): GameActionResult<CargoSortState> =
        GameActionResult(accepted = false, state = s, rejectionCode = code)

    private fun requireMatchesLevel(initial: CargoSortState, restored: CargoSortState) {
        require(restored.loopSize == initial.loopSize) {
            "restored loop size ${restored.loopSize} does not match level ${initial.loopSize}"
        }
        require(restored.maxBatchSize == initial.maxBatchSize) {
            "restored batch cap ${restored.maxBatchSize} does not match level ${initial.maxBatchSize}"
        }
        require(
            restored.sources.map { it.id to it.entranceSlot } ==
                initial.sources.map { it.id to it.entranceSlot },
        ) { "restored sources do not match the level layout" }
        require(
            restored.receivers.map { Triple(it.id, it.slot, it.color) to it.demand } ==
                initial.receivers.map { Triple(it.id, it.slot, it.color) to it.demand },
        ) { "restored receivers do not match the level layout" }
    }
}
