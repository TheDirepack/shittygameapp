package com.thedirepack.shittygameapp.modes.stacksort

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Controller for stack_sort. stack_sort is fully discrete: all work happens inside
 * [dispatch]; [step] is a documented no-op that never mutates state and returns no changes.
 *
 * Rejection order for [dispatch]: GAME_FINISHED (terminal outcome) first, then the
 * action-specific checks (index bounds, self transfer, empty source, full destination,
 * color mismatch, or NOTHING_TO_UNDO). Rejected actions never mutate state.
 *
 * Win is evaluated after every accepted action: every nonempty stack full and homogeneous.
 * Win takes precedence over any loss condition; stack_sort has no loss condition, so the
 * only terminal outcome is [Outcome.WON]. Terminal states reject all further dispatches.
 *
 * A restored state is used verbatim — its outcome and undo history are preserved, never
 * recomputed.
 */
class StackSortController(
    override val level: GameLevel<StackSortState, StackSortAction>,
    restoredState: StackSortState? = null,
) : GameController<StackSortState, StackSortAction, StackSortChange> {

    private var currentState: StackSortState

    override val state: StackSortState
        get() = currentState

    init {
        if (restoredState != null) {
            require(restoredState.stacks.size == level.initialState.stacks.size) {
                "restored state has ${restoredState.stacks.size} stacks, expected ${level.initialState.stacks.size}"
            }
            require(restoredState.capacity == level.initialState.capacity) {
                "restored capacity ${restoredState.capacity} does not match level capacity ${level.initialState.capacity}"
            }
            // The restored outcome is preserved verbatim; do not re-evaluate it.
            currentState = restoredState
        } else {
            currentState = level.initialState
        }
    }

    override fun dispatch(action: StackSortAction): GameActionResult<StackSortState> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return GameActionResult(accepted = false, state = s, rejectionCode = StackSortRejection.GAME_FINISHED)
        }
        return when (action) {
            is StackSortAction.Transfer -> dispatchTransfer(s, action)
            StackSortAction.Undo -> dispatchUndo(s)
        }
    }

    override fun step(): GameStepResult<StackSortState, StackSortChange> =
        // Fully discrete game: no automatic work exists, so step never mutates
        // and reports no changes.
        GameStepResult(currentState, emptyList())

    private fun dispatchTransfer(
        s: StackSortState,
        action: StackSortAction.Transfer,
    ): GameActionResult<StackSortState> {
        return when (val check = StackSortRules.checkTransfer(s.stacks, s.capacity, action.fromIndex, action.toIndex)) {
            is StackSortRules.TransferCheck.Rejected ->
                GameActionResult(accepted = false, state = s, rejectionCode = check.code)
            StackSortRules.TransferCheck.Ok -> {
                val (newStacks, count, color) =
                    StackSortRules.applyTransfer(s.stacks, s.capacity, action.fromIndex, action.toIndex)
                val move = StackSortMove(action.fromIndex, action.toIndex, count, color)
                val won = StackSortRules.isWon(newStacks, s.capacity)
                val nextHidden = if (s.hiddenCounts.isEmpty()) {
                    emptyList()
                } else {
                    s.hiddenCounts.mapIndexed { idx, hidden ->
                        if (idx == action.fromIndex) {
                            hidden.coerceAtMost((newStacks[idx].size - 1).coerceAtLeast(0))
                        } else {
                            hidden
                        }
                    }
                }
                currentState = s.copy(
                    stacks = newStacks,
                    undoHistory = s.undoHistory + move,
                    outcome = if (won) Outcome.WON else Outcome.RUNNING,
                    hiddenCounts = nextHidden,
                )
                GameActionResult(accepted = true, state = currentState, rejectionCode = null)
            }
        }
    }

    private fun dispatchUndo(s: StackSortState): GameActionResult<StackSortState> {
        val move = s.undoHistory.lastOrNull()
            ?: return GameActionResult(accepted = false, state = s, rejectionCode = StackSortRejection.NOTHING_TO_UNDO)

        // The restore is committed by the canonical transfer mechanic, exactly as the
        // forward move is; only the undo history and win re-evaluation live here.
        val newStacks = StackSortRules.applyUndo(s.stacks, s.capacity, move)

        // Undoing can complete a homogeneous stack, so re-evaluate the win rule.
        val won = StackSortRules.isWon(newStacks, s.capacity)
        currentState = s.copy(
            stacks = newStacks,
            undoHistory = s.undoHistory.dropLast(1),
            outcome = if (won) Outcome.WON else Outcome.RUNNING,
        )
        return GameActionResult(accepted = true, state = currentState, rejectionCode = null)
    }
}
