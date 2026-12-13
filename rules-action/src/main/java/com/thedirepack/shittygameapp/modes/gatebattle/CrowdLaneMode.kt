package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

data class CrowdLaneModeState(val config: CrowdLaneConfig, val crowd: CrowdLaneState) : ModeState {
    override val outcome: Outcome
        get() = when (crowd.outcome) {
            CrowdLaneOutcome.RUNNING -> Outcome.RUNNING
            CrowdLaneOutcome.WON -> Outcome.WON
            CrowdLaneOutcome.LOST -> Outcome.LOST
        }
}

sealed interface CrowdLaneAction {
    data class Aim(val lane: Int) : CrowdLaneAction
    data class SetFiring(val firing: Boolean) : CrowdLaneAction
}

data class CrowdLaneChange(val before: CrowdLaneState, val after: CrowdLaneState)

class CrowdLaneMode : GameMode<CrowdLaneModeState, CrowdLaneAction, CrowdLaneChange> {
    override val id = "crowd_lanes"
    override val rulesVersion = 1

    override fun create(
        level: GameLevel<CrowdLaneModeState, CrowdLaneAction>,
        restoredState: CrowdLaneModeState?,
    ): GameController<CrowdLaneModeState, CrowdLaneAction, CrowdLaneChange> =
        CrowdLaneController(level, restoredState ?: level.initialState)
}

private class CrowdLaneController(
    override val level: GameLevel<CrowdLaneModeState, CrowdLaneAction>,
    initial: CrowdLaneModeState,
) : GameController<CrowdLaneModeState, CrowdLaneAction, CrowdLaneChange> {
    private var current = initial
    override val state: CrowdLaneModeState get() = current

    override fun dispatch(action: CrowdLaneAction): GameActionResult<CrowdLaneModeState> {
        if (current.outcome != Outcome.RUNNING) return GameActionResult(false, current, "GAME_FINISHED")
        val mechanic = CrowdLaneMechanic(current.config)
        if (action is CrowdLaneAction.Aim && action.lane !in 0 until current.config.lanes) {
            return GameActionResult(false, current, "LANE_OUT_OF_BOUNDS")
        }
        val next = when (action) {
            is CrowdLaneAction.Aim -> mechanic.aim(current.crowd, action.lane)
            is CrowdLaneAction.SetFiring -> mechanic.setFiring(current.crowd, action.firing)
        }
        current = current.copy(crowd = next)
        return GameActionResult(true, current, null)
    }

    override fun step(): GameStepResult<CrowdLaneModeState, CrowdLaneChange> {
        val before = current.crowd
        val after = CrowdLaneMechanic(current.config).step(before)
        if (after == before) return GameStepResult(current, emptyList())
        current = current.copy(crowd = after)
        return GameStepResult(current, listOf(CrowdLaneChange(before, after)))
    }
}
