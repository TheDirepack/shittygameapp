package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Controller for block_exit.
 *
 * Rejection order: [BlockExitRejection.GAME_FINISHED] before any action-specific check.
 * Rejected actions never mutate state. Accepted actions push the prior piece layout and
 * outcome onto the undo stack; [BlockExitAction.Undo] reverts the most recent accepted
 * action (slides and exits alike) while the game is running. The game is fully discrete:
 * [step] only drains change records buffered by [dispatch] and is a no-op otherwise; it is
 * legal after the game is won so the final changes can be collected.
 *
 * Win: no required pieces remain on the board. Leaving an exit deletes the piece; when the
 * last required piece leaves, the outcome flips to [Outcome.WON]. There is no loss
 * condition; a stuck board is escaped via undo.
 */
class BlockExitController(
    override val level: GameLevel<BlockExitState, BlockExitAction>,
    restoredState: BlockExitState? = null,
) : GameController<BlockExitState, BlockExitAction, BlockExitChange> {

    private var current: BlockExitState

    init {
        if (restoredState != null) {
            val initial = level.initialState
            require(restoredState.width == initial.width && restoredState.height == initial.height) {
                "restored board dimensions must match the level"
            }
            require(restoredState.exits == initial.exits) {
                "restored exits must match the level definition"
            }
            current = restoredState
        } else {
            current = level.initialState
        }
    }

    override val state: BlockExitState
        get() = current

    override fun dispatch(action: BlockExitAction): GameActionResult<BlockExitState> {
        val s = current
        if (s.outcome != Outcome.RUNNING) {
            return rejected(s, BlockExitRejection.GAME_FINISHED)
        }
        return when (action) {
            is BlockExitAction.Slide -> dispatchSlide(s, action)
            BlockExitAction.Undo -> dispatchUndo(s)
        }
    }

    override fun step(): GameStepResult<BlockExitState, BlockExitChange> {
        val s = current
        if (s.pendingChanges.isEmpty()) {
            return GameStepResult(s, emptyList())
        }
        val drained = s.pendingChanges
        current = s.copy(pendingChanges = emptyList())
        return GameStepResult(current, drained)
    }

    private fun dispatchSlide(
        s: BlockExitState,
        action: BlockExitAction.Slide,
    ): GameActionResult<BlockExitState> {
        val piece = s.pieces.firstOrNull { it.id == action.pieceId }
            ?: return rejected(s, BlockExitRejection.PIECE_NOT_FOUND)
        if (piece.isFrozen) {
            return rejected(s, BlockExitRejection.FROZEN)
        }
        if (action.distance < 1) {
            return rejected(s, BlockExitRejection.INVALID_DISTANCE)
        }
        return when (val outcome = BlockExitRules.slide(s, piece, action.direction, action.distance)) {
            is BlockExitRules.SlideOutcome.Rejected -> rejected(s, outcome.code)
            is BlockExitRules.SlideOutcome.Slid -> {
                val newPieces = s.pieces.map { if (it.id == piece.id) outcome.piece else it }
                val change = BlockExitChange.Moved(
                    pieceId = piece.id,
                    fromCells = piece.cells.toSet(),
                    toCells = outcome.piece.cells.toSet(),
                )
                accepted(s, newPieces, listOf(change), s.outcome)
            }
            is BlockExitRules.SlideOutcome.Exited -> {
                val without = BlockExitRules.removeFromBoard(s, piece.id)
                val newPieces = without.pieces.map { remaining ->
                    if (remaining.freezeRemaining > 0) {
                        remaining.copy(freezeRemaining = remaining.freezeRemaining - 1)
                    } else {
                        remaining
                    }
                }
                val won = newPieces.none { it.required }
                val finalOutcome = if (won) Outcome.WON else s.outcome
                val changes = buildList {
                    add(BlockExitChange.Exited(pieceId = piece.id, exitId = outcome.exit.id, color = piece.color))
                    if (won) add(BlockExitChange.OutcomeChanged(from = Outcome.RUNNING, to = Outcome.WON))
                }
                accepted(s, newPieces, changes, finalOutcome)
            }
        }
    }

    private fun dispatchUndo(s: BlockExitState): GameActionResult<BlockExitState> {
        val entry = s.undoStack.lastOrNull()
            ?: return rejected(s, BlockExitRejection.NOTHING_TO_UNDO)
        val restored = s.copy(
            pieces = entry.pieces,
            outcome = entry.outcome,
            undoStack = s.undoStack.dropLast(1),
            pendingChanges = s.pendingChanges + BlockExitChange.Undone,
        )
        current = restored
        return GameActionResult(accepted = true, state = restored, rejectionCode = null)
    }

    private fun accepted(
        s: BlockExitState,
        newPieces: List<BlockExitPiece>,
        changes: List<BlockExitChange>,
        outcome: Outcome,
    ): GameActionResult<BlockExitState> {
        val next = s.copy(
            pieces = newPieces,
            outcome = outcome,
            undoStack = s.undoStack + BlockExitUndoEntry(pieces = s.pieces, outcome = s.outcome),
            pendingChanges = s.pendingChanges + changes,
        )
        current = next
        return GameActionResult(accepted = true, state = next, rejectionCode = null)
    }

    private fun rejected(s: BlockExitState, code: BlockExitRejection): GameActionResult<BlockExitState> =
        GameActionResult(accepted = false, state = s, rejectionCode = code.code)
}
