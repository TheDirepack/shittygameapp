package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.CellRemoval
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameState
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.LevelSpec
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.WitnessStep

class AntArtLevelGeneratorAdapter(
    private val delegate: LevelGenerator,
) : ModeLevelGenerator<GameState, String> {
    override val id: String get() = delegate.id
    override val version: Int get() = delegate.version

    override fun generate(seed: Long, levelIndex: Int): GameLevel<GameState, String> {
        val spec = delegate.generate(seed, com.thedirepack.shittygameapp.core.GenerationConfig(levelIndex = levelIndex))
        return spec.toGameLevel()
    }
}

private fun LevelSpec.toGameLevel(): GameLevel<GameState, String> = GameLevel(
    gameId = "ant_art",
    rulesVersion = 1,
    generatorId = generatorId,
    generatorVersion = generatorVersion,
    seed = seed,
    levelIndex = levelIndex,
    initialState = initialState,
    witness = witness.map { step ->
        when (step) {
            is WitnessStep.Dispatch -> GameWitnessStep.Action(step.sourceId)
            WitnessStep.Work -> GameWitnessStep.Work
        }
    },
)
