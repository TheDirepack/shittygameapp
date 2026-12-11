package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Deterministic generator for block_exit. Levels are built by reverse construction
 * ([BlockExitLayoutBuilder]) so a solution always exists; the reconstructed witness is
 * then replayed through the real controller and the level is only returned if it wins.
 */
class BlockExitGenerator : ModeLevelGenerator<BlockExitState, BlockExitAction> {
    override val id: String = "block_exit"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<BlockExitState, BlockExitAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val layout = BlockExitLayoutBuilder.build(seed, levelIndex)
        val initialState = BlockExitState(
            width = layout.width,
            height = layout.height,
            exits = layout.exits,
            pieces = layout.pieces,
            outcome = Outcome.RUNNING,
        )
        val level = GameLevel(
            gameId = "block_exit",
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = layout.witness.map { GameWitnessStep.Action(it) },
        )
        checkWitness(level)
        return level
    }

    /** Replays the witness through the real controller; throws if it does not win. */
    private fun checkWitness(level: GameLevel<BlockExitState, BlockExitAction>) {
        val controller = BlockExitMode().create(level)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    check(result.accepted) {
                        "generator produced illegal witness action $step (${result.rejectionCode})"
                    }
                }
                GameWitnessStep.Work -> Unit
            }
        }
        check(controller.state.outcome == Outcome.WON) {
            "generator witness did not win level (seed=${level.seed}, levelIndex=${level.levelIndex})"
        }
    }
}
