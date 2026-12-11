package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * Entry point for `gate_battle` (rules version 1).
 *
 * A supplied [restoredState] is authoritative and used as-is: it already
 * carries its own tick, pipeline, shot budget, and outcome, so future
 * behavior is preserved exactly and terminal outcomes are never recomputed.
 * Only `null` falls back to the level's generated initial state.
 */
class GateBattleMode : GameMode<GateBattleState, GateBattleAction, GateBattleChange> {

    override val id: String = "gate_battle"

    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<GateBattleState, GateBattleAction>,
        restoredState: GateBattleState?,
    ): GameController<GateBattleState, GateBattleAction, GateBattleChange> =
        GateBattleController(level, restoredState ?: level.initialState)
}
