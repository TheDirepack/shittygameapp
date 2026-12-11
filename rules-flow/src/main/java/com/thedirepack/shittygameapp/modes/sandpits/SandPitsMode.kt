package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * Sand Pits (`sand_pits`): a bounded field of falling colored grains and a rail of movable
 * receivers below it. The player slides receivers one column per dispatch; gravity advances
 * only in [GameController.step]. A receiver collects a grain atomically when the grain exits
 * through its compatible, open mouth with capacity remaining; wrong colors and full mouths
 * never collect. Drained-or-impossible fields lose; all mouths full wins.
 *
 * Restore semantics: a supplied [restoredState] is passed to the controller verbatim, including
 * its outcome, so resuming a saved game never diverges from the saved run.
 */
class SandPitsMode : GameMode<SandPitsState, SandPitsAction, SandPitsChange> {
    override val id: String = "sand_pits"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<SandPitsState, SandPitsAction>,
        restoredState: SandPitsState?,
    ): GameController<SandPitsState, SandPitsAction, SandPitsChange> =
        SandPitsController(level, restoredState)
}
