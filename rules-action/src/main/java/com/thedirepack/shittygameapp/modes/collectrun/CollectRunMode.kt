package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * collect_run: local fixed-step 2D collector. The player declares a four-way movement intent
 * ([CollectRunAction.SetIntent]); the fixed-step [CollectRunController.step] advances the collector,
 * absorbs in-range pickups, and grows the absorb radius at explicit pickup-count thresholds.
 *
 * Declared mode: finite collection objective — the level is won when every pickup is absorbed.
 * There is no hazard or timer in v1, so [Outcome.LOST][com.thedirepack.shittygameapp.core.Outcome.LOST]
 * is unused. Input is frame-rate independent: dispatch only records intent, never moves.
 */
class CollectRunMode : GameMode<CollectRunState, CollectRunAction, CollectRunChange> {
    override val id: String = GAME_ID
    override val rulesVersion: Int = RULES_VERSION

    override fun create(
        level: GameLevel<CollectRunState, CollectRunAction>,
        restoredState: CollectRunState?,
    ): GameController<CollectRunState, CollectRunAction, CollectRunChange> =
        CollectRunController(level, restoredState)

    companion object {
        const val GAME_ID: String = "collect_run"
        const val RULES_VERSION: Int = 1
    }
}
