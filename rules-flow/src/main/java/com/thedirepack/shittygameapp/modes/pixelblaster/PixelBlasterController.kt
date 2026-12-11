package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.RejectionReason

/**
 * Controller for pixel_blaster. Rejection precedence for dispatch:
 * GAME_FINISHED (terminal outcome) → SLOTS_FULL (no free belt slot) →
 * SOURCE_INACCESSIBLE (not the first queued blaster). Rejected dispatches never
 * change the state.
 *
 * Restoring with [restoredState] takes the supplied state verbatim, including its
 * outcome — it is not recomputed — so restore cannot diverge from the original run.
 * The target dimensions and belt size must match the level.
 */
class PixelBlasterController(
    override val level: GameLevel<PixelBlasterState, PixelBlasterAction>,
    restoredState: PixelBlasterState? = null,
) : GameController<PixelBlasterState, PixelBlasterAction, PixelBlasterChange> {
    private var currentState: PixelBlasterState

    override val state: PixelBlasterState
        get() = currentState

    init {
        if (restoredState != null) {
            require(
                restoredState.target.width == level.initialState.target.width &&
                    restoredState.target.height == level.initialState.target.height,
            ) { "restored target dimensions must match the level target" }
            currentState = restoredState
        } else {
            currentState = level.initialState
        }
    }

    override fun dispatch(action: PixelBlasterAction): GameActionResult<PixelBlasterState> =
        when (action) {
            is PixelBlasterAction.Dispatch -> dispatchBlaster(action.blasterId)
        }

    override fun step(): GameStepResult<PixelBlasterState, PixelBlasterChange> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return GameStepResult(s, emptyList())
        val result = PixelBlasterStepResolver.resolve(s)
        currentState = result.state
        return result
    }

    private fun dispatchBlaster(blasterId: String): GameActionResult<PixelBlasterState> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return rejected(s, RejectionReason.GAME_FINISHED)
        }
        val slot = s.belt.indexOfFirst { it == null }
        if (slot == -1) {
            return rejected(s, RejectionReason.SLOTS_FULL)
        }
        val first = s.queuedBlasters.firstOrNull()
        if (first == null || first.id != blasterId) {
            return rejected(s, RejectionReason.SOURCE_INACCESSIBLE)
        }
        val belt = s.belt.toMutableList()
        belt[slot] = first
        val moved = s.copy(
            queuedBlasters = s.queuedBlasters.drop(1),
            belt = belt.toList(),
        )
        currentState = moved.copy(outcome = PixelBlasterOutcome.evaluate(moved))
        return GameActionResult(accepted = true, state = currentState, rejectionCode = null)
    }

    private fun rejected(
        s: PixelBlasterState,
        reason: RejectionReason,
    ): GameActionResult<PixelBlasterState> =
        GameActionResult(accepted = false, state = s, rejectionCode = reason.name)
}
