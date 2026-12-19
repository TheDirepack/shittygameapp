package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.core.GridPosition
import kotlin.random.Random

/**
 * Deterministic merge_drop level generator, stable by (id, version, seed, levelIndex).
 *
 * Every level starts from an empty 4x4 board and spawns tiles through the real spawn
 * policy, with the level index folded into the stream. The starting tile count grows
 * with [initialTileCount] (capped at [MAX_INITIAL_TILES]): a crowded board is the mode's
 * primary difficulty knob, because the player starts closer to a lost position. From
 * [OBSTACLE_START] the board also carries static obstacle cells: they never hold a
 * tile, never accept a slide, and are excluded from spawns, which shrinks the effective
 * board further. Both the tile count and the obstacle set are only committed while at
 * least one slide stays legal, so no level is born in a terminal state.
 *
 * The witness is a deterministic action regression, not a solvability claim: at
 * generation time the first legal slide in stable direction order is replayed through
 * the real controller up to [WITNESS_ACTION_LIMIT] times and recorded. merge_drop is
 * endless, so witness regression tests pin spawn/action behavior instead of proving a
 * win.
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
        val slidePolicy = MergeDropSlidePolicy()
        repeat(initialTileCount(levelIndex)) {
            // The rng advances on every draw so each iteration proposes a fresh cell; a
            // spawn that would leave no legal slide is skipped (only the board is
            // discarded), so a crowded level stays playable and later tiles still land.
            val spawn = MergeDropSpawnPolicy.spawn(board, rng, nextItemId) ?: return@repeat
            rng = spawn.rng
            if (slidePolicy.hasLegalMove(spawn.board, spawn.nextItemId)) {
                board = spawn.board
                nextItemId = spawn.nextItemId
            }
        }
        // Obstacles come after the tiles so a candidate never covers a live tile and the
        // legal-slide check below runs against the real starting position.
        board = board.copy(obstacles = placeObstacles(seed, levelIndex, board, nextItemId))
        return MergeDropState(
            board = board,
            score = 0,
            rng = rng,
            nextItemId = nextItemId,
            undo = null,
            outcome = Outcome.RUNNING,
        )
    }

    /**
     * Starting tiles: one extra every [TILE_STEP] levels, capped at [MAX_INITIAL_TILES]
     * (half the 16-cell board), with the first [MergeDropState.INITIAL_TILES] on the
     * opening levels.
     */
    private fun initialTileCount(levelIndex: Int): Int =
        (MergeDropState.INITIAL_TILES + levelIndex / TILE_STEP).coerceAtMost(MAX_INITIAL_TILES)

    /**
     * Deterministic obstacle placement from an independent stream, so obstacle levels
     * keep the original spawn sequence. The count grows every [OBSTACLE_STEP] levels
     * up to [MAX_OBSTACLES], and candidate cells come from a seeded shuffle of the
     * row-major board minus the occupied cells. The first candidate count that keeps
     * at least one legal slide is committed; early levels and dead candidates fall
     * back to the plain board.
     *
     * [nextItemId] is the state's live id counter, so merge-output ids proposed while
     * checking a slide never collide with existing tiles.
     */
    private fun placeObstacles(
        seed: Long,
        levelIndex: Int,
        spawned: GridBoard<Int>,
        nextItemId: Long,
    ): Set<GridPosition> {
        if (levelIndex < OBSTACLE_START) return emptySet()
        val count = (1 + (levelIndex - OBSTACLE_START) / OBSTACLE_STEP).coerceAtMost(MAX_OBSTACLES)
        val occupied = spawned.items.flatMapTo(HashSet()) { it.cells }
        val stream = seed * OBSTACLE_STREAM_GAMMA + levelIndex * 31L
        val candidates = (0 until MergeDropState.BOARD_SIZE * MergeDropState.BOARD_SIZE)
            .filter { GridPosition(it / MergeDropState.BOARD_SIZE, it % MergeDropState.BOARD_SIZE) !in occupied }
            .shuffled(Random(stream))
            .map { GridPosition(it / MergeDropState.BOARD_SIZE, it % MergeDropState.BOARD_SIZE) }
        val slidePolicy = MergeDropSlidePolicy()
        for (take in count downTo 1) {
            val obstacles = candidates.take(take).toSet()
            if (slidePolicy.hasLegalMove(spawned.copy(obstacles = obstacles), nextItemId)) {
                return obstacles
            }
        }
        return emptySet()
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

        /** First level that carries obstacle cells. */
        const val OBSTACLE_START = 4

        /** Levels between obstacle-count increases. */
        const val OBSTACLE_STEP = 4

        /** Most obstacle cells any board carries. */
        const val MAX_OBSTACLES = 3

        /** Levels between starting-tile-count increases. */
        const val TILE_STEP = 3

        /** Most tiles a level starts with (half the 16-cell board). */
        const val MAX_INITIAL_TILES = 8

        /** Independent stream multiplier for obstacle placement. */
        private const val OBSTACLE_STREAM_GAMMA = -7046029254386353131L
    }
}
