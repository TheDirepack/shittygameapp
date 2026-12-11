package com.thedirepack.shittygameapp.modes.connectpairs

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * Connect-pairs (flow-style) mode: draw ordered orthogonal paths between matching
 * endpoints without sharing cells or crossing another color, and cover every required
 * cell to win.
 *
 * Restore semantics: a supplied [restoredState] is passed to the controller verbatim,
 * including its outcome, paths and active pair, so resuming a saved game never diverges
 * from the saved run.
 */
class ConnectPairsMode : GameMode<ConnectPairsState, ConnectPairsAction, ConnectPairsChange> {
    override val id: String = "connect_pairs"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<ConnectPairsState, ConnectPairsAction>,
        restoredState: ConnectPairsState?,
    ): GameController<ConnectPairsState, ConnectPairsAction, ConnectPairsChange> =
        ConnectPairsController(level, restoredState)
}
