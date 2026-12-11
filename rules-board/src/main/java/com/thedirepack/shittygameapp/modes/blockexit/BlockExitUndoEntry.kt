package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.Outcome

/** Snapshot of everything an [BlockExitAction.Undo] reverts: piece layout and outcome. Exits are static level features and are never stored. */
data class BlockExitUndoEntry(
    val pieces: List<BlockExitPiece>,
    val outcome: Outcome,
)
