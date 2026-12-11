package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Deterministic generator for scene_fix levels.
 *
 * Selection and geometry depend only on ([id], [version], [seed], [levelIndex]): the seed is
 * mixed with the level index to pick one of the authored templates, and the template's
 * seeded jitter perturbs each shape independently by at most one cell per axis. No
 * platform-global randomness is used.
 *
 * The emitted witness applies each fix's intended tool to its intended region, in authored
 * order. Before returning, the generator replays the witness through the real controller
 * and requires a clean WON outcome with zero mistakes; a template that fails this check
 * fails fast instead of shipping an unwinnable level.
 */
class SceneFixGenerator : ModeLevelGenerator<SceneFixState, SceneFixAction> {
    override val id: String = "scene_fix"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<SceneFixState, SceneFixAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0, was $levelIndex" }
        val rng = SceneFixRandom(SceneFixRandom.mix(seed, levelIndex))
        val builder = SceneFixTemplates.ALL[rng.nextInt(SceneFixTemplates.ALL.size)]
        val initialState = builder(rng)

        val witness = initialState.fixes.map { fix ->
            GameWitnessStep.Action(SceneFixAction.ApplyTool(fix.toolId, fix.regionId))
        }
        val level = GameLevel<SceneFixState, SceneFixAction>(
            gameId = GAME_ID,
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = witness,
        )

        // Self-check: replay the witness through the real controller. The witness must
        // win with no mistakes; otherwise the template is broken and fails fast.
        val game = SceneFixMode().create(level)
        for (step in level.witness) {
            val result = when (step) {
                is GameWitnessStep.Action -> game.dispatch(step.action)
                GameWitnessStep.Work -> continue
            }
            check(result.accepted) { "witness action rejected: $step" }
        }
        check(game.state.outcome == Outcome.WON) { "witness did not win; outcome=${game.state.outcome}" }
        check(game.state.mistakes == 0) { "witness produced ${game.state.mistakes} mistakes" }
        return level
    }

    private companion object {
        const val GAME_ID = "scene_fix"
    }
}
