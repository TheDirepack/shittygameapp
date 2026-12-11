package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * Entry point for the `rope_release` mode. Restoring passes the supplied
 * [RopeReleaseState] straight into the controller so ticksElapsed, flight/rest
 * counters and any terminal outcome are preserved verbatim and future behavior
 * is identical to the uninterrupted run.
 */
class RopeReleaseMode : GameMode<RopeReleaseState, RopeReleaseAction, RopeReleaseChange> {

    override val id: String = GAME_ID

    override val rulesVersion: Int = RULES_VERSION

    override fun create(
        level: GameLevel<RopeReleaseState, RopeReleaseAction>,
        restoredState: RopeReleaseState?,
    ): RopeReleaseController {
        return RopeReleaseController(level, restoredState)
    }

    companion object {
        const val GAME_ID = "rope_release"
        const val RULES_VERSION = 1
    }
}
