package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

class BlockExitMode : GameMode<BlockExitState, BlockExitAction, BlockExitChange> {
    override val id: String = "block_exit"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<BlockExitState, BlockExitAction>,
        restoredState: BlockExitState?,
    ): GameController<BlockExitState, BlockExitAction, BlockExitChange> =
        BlockExitController(level, restoredState)
}
