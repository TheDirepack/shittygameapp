package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a block-exit board.
 *
 * Restore semantics: a restored instance is taken verbatim — pieces, outcome, undo stack and
 * pending changes are preserved exactly and the outcome is never recomputed. The validity
 * invariants (bounds, unique ids/slots, no overlapping cells) are enforced by [init], so a
 * corrupt snapshot fails fast at construction.
 */
data class BlockExitState(
    val width: Int,
    val height: Int,
    val exits: List<Exit>,
    val pieces: List<BlockExitPiece>,
    override val outcome: Outcome,
    val undoStack: List<BlockExitUndoEntry> = emptyList(),
    val pendingChanges: List<BlockExitChange> = emptyList(),
) : ModeState {
    init {
        require(width > 0 && height > 0) { "board dimensions must be positive" }
        require(exits.map { it.id }.distinct().size == exits.size) { "duplicate exit id" }
        require(exits.map { it.side to it.index }.distinct().size == exits.size) { "duplicate exit slot" }
        for (exit in exits) {
            val limit = if (exit.side == Direction.LEFT || exit.side == Direction.RIGHT) height else width
            require(exit.index in 0 until limit) { "exit ${exit.id} index ${exit.index} out of bounds" }
        }
        require(pieces.map { it.id }.distinct().size == pieces.size) { "duplicate piece id" }
        for (piece in pieces) {
            for (cell in piece.cells) {
                require(cell.row in 0 until height && cell.column in 0 until width) {
                    "piece ${piece.id} occupies out-of-bounds cell $cell"
                }
            }
        }
        val occupied = pieces.flatMap { it.cells }
        require(occupied.distinct().size == occupied.size) { "pieces overlap" }
    }

    /** Required pieces still on the board. Reaching zero wins the game. */
    val requiredRemaining: Int get() = pieces.count { it.required }
}
