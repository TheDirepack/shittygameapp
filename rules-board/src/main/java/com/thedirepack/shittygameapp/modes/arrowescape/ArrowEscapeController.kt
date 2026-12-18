package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Controller for arrow_escape.
 *
 * Rejection order: [ArrowEscapeRejection.GAME_FINISHED] before any action-specific check.
 * Rejected actions never mutate state. An accepted tap removes the arrow atomically through
 * the shared occupancy engine after the engine validates its swept path; invalid taps
 * (unknown or removed arrow, blocked sweep) do nothing. A tap on a frozen arrow is accepted
 * but only cracks one layer of ice, leaving the arrow on the board.
 *
 * Win: the board holds no arrows. There is no loss condition; an unsolvable board simply
 * stays running (generators never produce one).
 *
 * The game is fully discrete: [step] only drains change records buffered by [dispatch] and
 * is a no-op otherwise; it is legal after the game is won so the final changes can be
 * collected. A restored state is taken verbatim — outcome, removal history and pending
 * changes are preserved, never recomputed.
 */
class ArrowEscapeController(
    override val level: GameLevel<ArrowEscapeState, ArrowEscapeAction>,
    restoredState: ArrowEscapeState? = null,
) : GameController<ArrowEscapeState, ArrowEscapeAction, ArrowEscapeChange> {

    private var current: ArrowEscapeState

    init {
        if (restoredState != null) {
            val initial = level.initialState
            require(restoredState.width == initial.width && restoredState.height == initial.height) {
                "restored board dimensions must match the level"
            }
            current = restoredState
        } else {
            current = level.initialState
        }
    }

    override val state: ArrowEscapeState
        get() = current

    override fun dispatch(action: ArrowEscapeAction): GameActionResult<ArrowEscapeState> {
        val s = current
        if (s.outcome != Outcome.RUNNING) {
            return rejected(s, ArrowEscapeRejection.GAME_FINISHED)
        }
        return when (action) {
            is ArrowEscapeAction.Tap -> dispatchTap(s, action)
        }
    }

    override fun step(): GameStepResult<ArrowEscapeState, ArrowEscapeChange> {
        val s = current
        if (s.pendingChanges.isEmpty()) {
            return GameStepResult(s, emptyList())
        }
        current = s.copy(pendingChanges = emptyList())
        return GameStepResult(current, s.pendingChanges)
    }

    private fun dispatchTap(
        s: ArrowEscapeState,
        action: ArrowEscapeAction.Tap,
    ): GameActionResult<ArrowEscapeState> {
        val arrow = s.arrow(action.arrowId)
            ?: return rejected(s, ArrowEscapeRejection.ARROW_NOT_FOUND)
        if (arrow.isFrozen) {
            val iceRemaining = arrow.iceRemaining - 1
            val next = s.copy(
                arrows = s.arrows.map { if (it.id == arrow.id) it.copy(iceRemaining = iceRemaining) else it },
                pendingChanges = s.pendingChanges + ArrowEscapeChange.IceCracked(arrow.id, iceRemaining),
            )
            current = next
            return GameActionResult(accepted = true, state = next, rejectionCode = null)
        }
        val board = ArrowEscapeRules.gridBoardOf(s)
        val swept = ArrowEscapeRules.sweptCells(arrow, s.width, s.height)
        if (ArrowEscapeRules.sweepBlocked(board, swept)) {
            return rejected(s, ArrowEscapeRejection.SWEEP_BLOCKED)
        }
        ArrowEscapeRules.removeArrow(board, arrow.id)
        val remaining = s.arrows.filterNot { it.id == arrow.id }
        val won = remaining.isEmpty()
        val next = s.copy(
            arrows = remaining,
            removals = s.removals + arrow.id,
            pendingChanges = s.pendingChanges + buildList {
                add(ArrowEscapeChange.Removed(arrow.id, arrow.direction))
                if (won) add(ArrowEscapeChange.OutcomeChanged(from = Outcome.RUNNING, to = Outcome.WON))
            },
            outcome = if (won) Outcome.WON else s.outcome,
        )
        current = next
        return GameActionResult(accepted = true, state = next, rejectionCode = null)
    }

    private fun rejected(s: ArrowEscapeState, code: ArrowEscapeRejection): GameActionResult<ArrowEscapeState> =
        GameActionResult(accepted = false, state = s, rejectionCode = code.code)
}
