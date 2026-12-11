package com.thedirepack.shittygameapp.modes.regionlogic

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * 4x4 region-logic (Sudoku-style) mode: rows, columns and 2x2 boxes each hold 1..4.
 *
 * Restore semantics: a supplied [restoredState] is passed to the controller verbatim,
 * including its outcome, so resuming a saved game never diverges from the saved run.
 */
class RegionLogicMode : GameMode<RegionLogicState, RegionLogicAction, RegionLogicChange> {
    override val id: String = "region_logic"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<RegionLogicState, RegionLogicAction>,
        restoredState: RegionLogicState?,
    ): GameController<RegionLogicState, RegionLogicAction, RegionLogicChange> =
        RegionLogicController(level, restoredState)
}
