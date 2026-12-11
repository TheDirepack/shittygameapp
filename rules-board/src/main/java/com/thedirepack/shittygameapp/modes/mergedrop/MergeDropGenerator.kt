package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard

/**
 * Deterministic merge_drop level generator, stable by (id, version, seed, levelIndex).
 *
 * Every level starts from an empty 4x4 board and spawns
 * [MergeDropState.INITIAL_TILES] tiles through the real spawn policy, with the level
 * index folded into the stream. The witness is a deterministic action regression,
 * not a solvability claim: at generation time the first legal slide in stable
 * direction order is replayed through the real controller up to
 * [WITNESS_ACTION_LIMIT] times and recorded. merge_drop is endless, so witness
 * regression tests pin spawn/action behavior instead of proving a win.
 */
class MergeDropGenerator : ModeLevelGenerator<MergeDropState, MergeDropAction> {
    override val id: String = "merge_drop"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<MergeDropState, MergeDropAction> {
        val initial = initialState(seed, levelIndex)
        val witness = regressionWitness(initial, seed, levelIndex)
        return GameLevel(
            gameId = MergeDropMode.GAME_ID,
            rulesVersion = MergeDropMode.RULES_VERSION,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initial,
            witness = witness,
        )
    }

    private fun initialState(seed: Long, levelIndex: Int): MergeDropState {
        var rng = seed xor (levelIndex * LEVEL_INDEX_GAMMA)
        var board = GridBoard<Int>(MergeDropState.BOARD_SIZE, MergeDropState.BOARD_SIZE)
        var nextItemId = 1L
        repeat(MergeDropState.INITIAL_TILES) {
            val spawn = checkNotNull(MergeDropSpawnPolicy.spawn(board, rng, nextItemId)) {
                "an empty board always has room for an initial tile"
            }
            board = spawn.board
            rng = spawn.rng
            nextItemId = spawn.nextItemId
        }
        return MergeDropState(
            board = board,
            score = 0,
            rng = rng,
            nextItemId = nextItemId,
            undo = null,
            outcome = Outcome.RUNNING,
        )
    }

    private fun regressionWitness(
        initial: MergeDropState,
        seed: Long,
        levelIndex: Int,
    ): List<GameWitnessStep<MergeDropAction>> {
        val level = GameLevel<MergeDropState, MergeDropAction>(
            gameId = MergeDropMode.GAME_ID,
            rulesVersion = MergeDropMode.RULES_VERSION,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initial,
            witness = emptyList(),
        )
        val controller = MergeDropMode().create(level, null)
        val witness = ArrayList<GameWitnessStep<MergeDropAction>>()
        while (witness.size < WITNESS_ACTION_LIMIT) {
            val direction = DropDirection.entries.firstOrNull { candidate ->
                controller.dispatch(MergeDropAction.Slide(candidate)).accepted
            } ?: break
            witness += GameWitnessStep.Action(MergeDropAction.Slide(direction))
        }
        return witness
    }

    companion object {
        private const val WITNESS_ACTION_LIMIT = 12
        private const val LEVEL_INDEX_GAMMA = -7046029254386353131L
    }
}
