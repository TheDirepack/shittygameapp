package com.thedirepack.shittygameapp.modes.blockexit

/** Player intents. [Slide] moves a piece any number of cells in one direction; [Undo] reverts the last accepted action. */
sealed interface BlockExitAction {
    /**
     * Slide [pieceId] [distance] cells towards [direction]. If the slide would carry the
     * piece past the boundary, it exits instead, but only through a compatible exit
     * (side == [direction], index == the piece's aligned line, matching color); the whole
     * piece leaves atomically or the action is rejected. [distance] must be >= 1.
     */
    data class Slide(val pieceId: String, val direction: Direction, val distance: Int) : BlockExitAction

    /** Restores the state recorded before the last accepted action. Rejected when the stack is empty. */
    data object Undo : BlockExitAction
}
