package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/** arrow_escape: remove every grid arrow by tapping only arrows with a clear swept path. */
object ArrowEscapeMode : GameMode<ArrowEscapeState, ArrowEscapeAction, ArrowEscapeChange> {
    const val ID = "arrow_escape"

    override val id: String = ID
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<ArrowEscapeState, ArrowEscapeAction>,
        restoredState: ArrowEscapeState?,
    ): GameController<ArrowEscapeState, ArrowEscapeAction, ArrowEscapeChange> =
        ArrowEscapeController(level, restoredState)
}
