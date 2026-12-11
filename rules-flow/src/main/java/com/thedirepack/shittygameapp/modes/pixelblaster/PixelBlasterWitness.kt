package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Plays a candidate level through the real [PixelBlasterController] using the only
 * sensible heuristic (dispatch whenever a belt slot is free, otherwise step) and
 * records the exact action/work sequence as a witness. Returns the witness when the
 * run reaches [Outcome.WON], or null when the candidate level stalls in a loss or
 * exceeds the step bound — the caller then regenerates with a derived seed.
 */
internal object PixelBlasterWitness {
    private const val MAX_STEPS = 20_000

    fun simulate(
        initialState: PixelBlasterState,
        gameId: String,
        generatorId: String,
        generatorVersion: Int,
        seed: Long,
        levelIndex: Int,
    ): List<GameWitnessStep<PixelBlasterAction>>? {
        val provisional = GameLevel<PixelBlasterState, PixelBlasterAction>(
            gameId = gameId,
            rulesVersion = 1,
            generatorId = generatorId,
            generatorVersion = generatorVersion,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = emptyList(),
        )
        val controller = PixelBlasterController(provisional)
        val witness = mutableListOf<GameWitnessStep<PixelBlasterAction>>()
        var guard = 0
        while (controller.state.outcome == Outcome.RUNNING) {
            if (++guard > MAX_STEPS) return null
            val s = controller.state
            if (s.queuedBlasters.isNotEmpty() && s.belt.any { it == null }) {
                val action = PixelBlasterAction.Dispatch(s.queuedBlasters.first().id)
                val result = controller.dispatch(action)
                if (!result.accepted) return null
                witness += GameWitnessStep.Action(action)
            } else {
                controller.step()
                witness += GameWitnessStep.Work
            }
        }
        return if (controller.state.outcome == Outcome.WON) witness else null
    }
}
