package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/** GameMode entry point for pixel_blaster. See docs/GAME_MODES.md. */
class PixelBlasterMode : GameMode<PixelBlasterState, PixelBlasterAction, PixelBlasterChange> {
    override val id: String = "pixel_blaster"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<PixelBlasterState, PixelBlasterAction>,
        restoredState: PixelBlasterState?,
    ): GameController<PixelBlasterState, PixelBlasterAction, PixelBlasterChange> =
        PixelBlasterController(level, restoredState)
}
