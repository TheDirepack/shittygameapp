package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * merge_drop: 4x4 2048-style endless score mode composed from the shared
 * grid/drop/merge mechanics. A slide moves every tile, merges each equal adjacent
 * pair at most once per action, and spawns one seeded tile only when the board
 * changed. The game is lost when no move or merge is legal.
 */
class MergeDropMode : GameMode<MergeDropState, MergeDropAction, MergeDropChange> {
    override val id: String = GAME_ID
    override val rulesVersion: Int = RULES_VERSION

    /**
     * Preserves a supplied [restoredState] and its future rng behavior exactly;
     * outcomes are never recomputed during restore.
     */
    override fun create(
        level: GameLevel<MergeDropState, MergeDropAction>,
        restoredState: MergeDropState?,
    ): GameController<MergeDropState, MergeDropAction, MergeDropChange> =
        MergeDropController(level, restoredState ?: level.initialState)

    companion object {
        const val GAME_ID = "merge_drop"
        const val RULES_VERSION = 1
    }
}
