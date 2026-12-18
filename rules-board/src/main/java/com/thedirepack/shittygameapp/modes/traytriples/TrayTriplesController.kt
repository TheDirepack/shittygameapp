package com.thedirepack.shittygameapp.modes.traytriples

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Controller for tray triples.
 *
 * Rejection order for [dispatch]: GAME_FINISHED (terminal outcome) → ITEM_NOT_FOUND →
 * ITEM_LOCKED → ITEM_NOT_EXPOSED. Rejected actions never mutate state.
 *
 * Accepted tap pipeline, applied atomically:
 *  1. remove the item from the board,
 *  2. append it to the tray,
 *  3. clear every complete category triple (see [TrayTriplesRules.resolveTriples]),
 *  4. when at least one triple cleared, thaw every still-locked board item by one.
 *
 * Outcome after resolution, win first: board and tray both empty → WON; otherwise a
 * tray that still holds [TrayTriplesRules.TRAY_CAPACITY] items → LOST; otherwise a
 * board with no items left and a non-empty tray → LOST (no taps remain and a triple can
 * never form again); otherwise RUNNING. A stable tray never contains a triple, so a
 * non-empty tray on an empty board is unrecoverable.
 *
 * [step] is a documented no-op: the game is fully discrete and has no automatic work.
 * It returns the current state and no changes, even after a terminal outcome.
 */
class TrayTriplesController(
    override val level: GameLevel<TrayTriplesState, TrayTriplesAction>,
    restoredState: TrayTriplesState? = null,
) : GameController<TrayTriplesState, TrayTriplesAction, Unit> {

    private var currentState: TrayTriplesState = restoredState ?: level.initialState

    override val state: TrayTriplesState
        get() = currentState

    override fun dispatch(action: TrayTriplesAction): GameActionResult<TrayTriplesState> =
        when (action) {
            is TrayTriplesAction.Tap -> tap(action.itemId)
        }

    override fun step(): GameStepResult<TrayTriplesState, Unit> =
        GameStepResult(currentState, emptyList())

    private fun tap(itemId: String): GameActionResult<TrayTriplesState> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return rejected(s, TrayTriplesRejection.GAME_FINISHED)
        }
        val item = s.boardItems.firstOrNull { it.id == itemId }
            ?: return rejected(s, TrayTriplesRejection.ITEM_NOT_FOUND)
        if (item.isLocked) {
            return rejected(s, TrayTriplesRejection.ITEM_LOCKED)
        }
        if (!TrayTriplesRules.isExposed(item, s.boardItems)) {
            return rejected(s, TrayTriplesRejection.ITEM_NOT_EXPOSED)
        }
        val boardWithoutTapped = s.boardItems.filterNot { it.id == item.id }
        val trayWithTapped = s.tray + item
        val tray = TrayTriplesRules.resolveTriples(trayWithTapped)
        val cleared = trayWithTapped.size - tray.size
        val board = if (cleared > 0) TrayTriplesRules.thawLocked(boardWithoutTapped) else boardWithoutTapped
        val outcome = when {
            board.isEmpty() && tray.isEmpty() -> Outcome.WON
            tray.size >= TrayTriplesRules.TRAY_CAPACITY -> Outcome.LOST
            board.isEmpty() -> Outcome.LOST
            else -> Outcome.RUNNING
        }
        currentState = s.copy(boardItems = board, tray = tray, outcome = outcome)
        return GameActionResult(accepted = true, state = currentState)
    }

    private fun rejected(
        state: TrayTriplesState,
        reason: TrayTriplesRejection,
    ): GameActionResult<TrayTriplesState> =
        GameActionResult(accepted = false, state = state, rejectionCode = reason.name)
}
