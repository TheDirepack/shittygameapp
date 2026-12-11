package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * Mode entry point for shape_board: a square grid with a deterministic offered bag of
 * shapes; a shape is placeable only when its complete transformed footprint fits;
 * complete rows and columns clear simultaneously with intersection cells removed
 * once; an emptied hand refills deterministically. The default endless score mode
 * loses only when none of the offered shapes fits; the finite Lines-target variant
 * wins at its threshold with the win taking precedence.
 *
 * rulesVersion 1 per docs/GAME_MODES.md.
 */
class ShapeBoardMode : GameMode<ShapeBoardState, ShapeBoardAction, ShapeBoardChange> {
    override val id: String = "shape_board"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<ShapeBoardState, ShapeBoardAction>,
        restoredState: ShapeBoardState?,
    ): GameController<ShapeBoardState, ShapeBoardAction, ShapeBoardChange> =
        ShapeBoardController(level, restoredState)
}
