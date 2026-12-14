package com.thedirepack.shittygameapp.modes.blockexit

/** Stable machine-readable rejection codes carried by [com.thedirepack.shittygameapp.core.GameActionResult.rejectionCode]. */
enum class BlockExitRejection {
    /** The game is already terminal; no further actions are accepted. */
    GAME_FINISHED,

    /** No piece with the requested id exists (unknown or already exited). */
    PIECE_NOT_FOUND,

    /** Slide distance was less than 1. */
    INVALID_DISTANCE,

    /** A swept cell is occupied or otherwise not placeable; nothing moved. */
    BLOCKED,

    /** Leaving the board requires a compatible exit: side == movement direction, exit index == the piece's aligned line, and the piece is a straight line along that direction. */
    EXIT_NOT_ALIGNED,

    /** An exit exists on the target line but its color does not match the piece. */
    EXIT_COLOR_MISMATCH,

    /** [BlockExitAction.Undo] with an empty undo stack. */
    NOTHING_TO_UNDO,

    /** The target piece is frozen in ice until other pieces exit and thaw it. */
    FROZEN,
    ;

    val code: String get() = name
}
