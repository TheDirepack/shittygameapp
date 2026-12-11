package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.drop.DropDirection

/** Domain intents for merge_drop. Slides address directions, not screen coordinates. */
sealed interface MergeDropAction {
    /**
     * Slide every tile in [direction]; each equal adjacent pair merges at most once
     * per action, and one seeded tile spawns only when the board changed.
     */
    data class Slide(val direction: DropDirection) : MergeDropAction

    /** Revert board, score and spawn rng to the state before the last accepted slide. */
    data object Undo : MergeDropAction
}
