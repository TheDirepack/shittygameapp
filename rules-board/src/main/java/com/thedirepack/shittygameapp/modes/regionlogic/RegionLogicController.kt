package com.thedirepack.shittygameapp.modes.regionlogic

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

// Rejection codes (stable strings, not the shared RejectionReason enum, which is
// specific to the ant-art prototype's needs):
const val REGION_LOGIC_REJECTION_GAME_FINISHED = "GAME_FINISHED"
const val REGION_LOGIC_REJECTION_OUT_OF_BOUNDS = "OUT_OF_BOUNDS"
const val REGION_LOGIC_REJECTION_INVALID_VALUE = "INVALID_VALUE"
const val REGION_LOGIC_REJECTION_CLUE_CELL = "CLUE_CELL"

/**
 * Controller for the 4x4 region-logic (Sudoku-style) puzzle.
 *
 * Rejection order: GAME_FINISHED, then OUT_OF_BOUNDS, then per-action checks.
 * Rejected actions never mutate state. Accepted actions are atomic: the new state —
 * including the derived conflict set and the re-evaluated outcome — is produced in one
 * step.
 *
 * Win requires a full grid with zero conflicts. There is no lose condition: the game
 * simply keeps reporting conflicts until the board is solved. LOST is unused.
 *
 * Restored states are taken verbatim; their outcome is preserved, never recomputed.
 */
class RegionLogicController(
    override val level: GameLevel<RegionLogicState, RegionLogicAction>,
    restoredState: RegionLogicState? = null,
) : GameController<RegionLogicState, RegionLogicAction, RegionLogicChange> {

    private var currentState: RegionLogicState = restoredState ?: level.initialState

    init {
        require(currentState.cells.size == REGION_LOGIC_CELLS) { "restored state has wrong board size" }
    }

    override val state: RegionLogicState
        get() = currentState

    override fun dispatch(action: RegionLogicAction): GameActionResult<RegionLogicState> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return rejected(s, REGION_LOGIC_REJECTION_GAME_FINISHED)
        }
        return when (action) {
            is RegionLogicAction.Assign -> assign(s, action)
            is RegionLogicAction.Clear -> clear(s, action)
        }
    }

    override fun step(): GameStepResult<RegionLogicState, RegionLogicChange> {
        // Region logic is fully discrete: there is no automatic work to advance.
        return GameStepResult(currentState, emptyList())
    }

    private fun assign(
        s: RegionLogicState,
        action: RegionLogicAction.Assign,
    ): GameActionResult<RegionLogicState> {
        val index = boundsCheckedIndex(action.row, action.col)
            ?: return rejected(s, REGION_LOGIC_REJECTION_OUT_OF_BOUNDS)
        if (!RegionLogicConstraints.isValidValue(action.value)) {
            return rejected(s, REGION_LOGIC_REJECTION_INVALID_VALUE)
        }
        if (index in s.clues) {
            return rejected(s, REGION_LOGIC_REJECTION_CLUE_CELL)
        }
        val cells = s.cells.toMutableList()
        cells[index] = action.value
        return accepted(s, cells)
    }

    private fun clear(
        s: RegionLogicState,
        action: RegionLogicAction.Clear,
    ): GameActionResult<RegionLogicState> {
        val index = boundsCheckedIndex(action.row, action.col)
            ?: return rejected(s, REGION_LOGIC_REJECTION_OUT_OF_BOUNDS)
        if (index in s.clues) {
            return rejected(s, REGION_LOGIC_REJECTION_CLUE_CELL)
        }
        val cells = s.cells.toMutableList()
        cells[index] = 0
        return accepted(s, cells)
    }

    private fun accepted(s: RegionLogicState, cells: List<Int>): GameActionResult<RegionLogicState> {
        val outcome = if (RegionLogicConstraints.isSolved(cells)) Outcome.WON else Outcome.RUNNING
        currentState = s.copy(cells = cells, movesMade = s.movesMade + 1, outcome = outcome)
        return GameActionResult(accepted = true, state = currentState, rejectionCode = null)
    }

    private fun rejected(s: RegionLogicState, code: String): GameActionResult<RegionLogicState> =
        GameActionResult(accepted = false, state = s, rejectionCode = code)

    private fun boundsCheckedIndex(row: Int, col: Int): Int? {
        if (row < 0 || row >= REGION_LOGIC_SIZE) return null
        if (col < 0 || col >= REGION_LOGIC_SIZE) return null
        return regionLogicIndex(row, col)
    }
}
