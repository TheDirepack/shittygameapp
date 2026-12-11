package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.CellRemoval
import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode
import com.thedirepack.shittygameapp.core.GameState
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.LevelSpec
import com.thedirepack.shittygameapp.core.WitnessStep

class AntArtMode : GameMode<GameState, String, CellRemoval> {
    override val id: String = "ant_art"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<GameState, String>,
        restoredState: GameState?,
    ): GameController<GameState, String, CellRemoval> {
        val spec = level.toLevelSpec()
        val game = if (restoredState == null) AntArtGame(spec) else AntArtGame(spec, restoredState)
        return AntArtGenericController(level, game)
    }
}

private fun GameLevel<GameState, String>.toLevelSpec(): LevelSpec = LevelSpec(
    seed = seed,
    levelIndex = levelIndex,
    generatorId = generatorId,
    generatorVersion = generatorVersion,
    fullArt = initialState.target,
    initialState = initialState,
    witness = witness.map { step ->
        when (step) {
            is GameWitnessStep.Action -> WitnessStep.Dispatch(step.action)
            GameWitnessStep.Work -> WitnessStep.Work
        }
    },
)

private class AntArtGenericController(
    override val level: GameLevel<GameState, String>,
    private val game: AntArtGame,
) : GameController<GameState, String, CellRemoval> {
    override val state: GameState get() = game.state

    override fun dispatch(action: String): GameActionResult<GameState> {
        val result = game.dispatch(action)
        return GameActionResult(result.accepted, result.state, result.rejectionReason?.name)
    }

    override fun step(): GameStepResult<GameState, CellRemoval> {
        val result = game.step()
        return GameStepResult(result.state, result.removals)
    }
}
