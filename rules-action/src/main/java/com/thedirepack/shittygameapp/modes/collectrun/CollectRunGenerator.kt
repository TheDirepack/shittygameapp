package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import kotlin.random.Random

/**
 * Deterministic collect_run generator.
 *
 * Same (id, version, seed, levelIndex) always yields the identical level. A per-level seed is
 * derived from `seed` and `levelIndex` with the golden-ratio mix so consecutive level indices
 * produce independent layouts. All layout randomness flows through that one [Random] stream, in a
 * fixed order: wall layout attempts, then pickup selection. No platform-global randomness is used.
 *
 * Layout: a square board with scattered interior wall cells; the spawn (center) and its immediate
 * neighbourhood are always kept free. A layout is accepted only when the spawn's reachable region
 * covers enough cells for the pickup set; otherwise another attempt is drawn, falling back to an
 * open board after [MAX_ATTEMPTS]. Pickups are placed on distinct reachable cells, ordered row-major
 * with stable ids, so every generated pickup is reachable by construction.
 *
 * The emitted [GameLevel.witness] is produced by replaying a greedy nearest-pickup strategy through
 * the real controller, so replaying the witness always wins. Board sizes grow mildly with
 * [levelIndex]; pickup counts are capped to keep witnesses short.
 */
class CollectRunGenerator : ModeLevelGenerator<CollectRunState, CollectRunAction> {

    override val id: String = GAME_ID
    override val version: Int = GENERATOR_VERSION

    override fun generate(seed: Long, levelIndex: Int): GameLevel<CollectRunState, CollectRunAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val rng = Random(mixSeed(seed, levelIndex))
        val size = (BASE_SIZE + levelIndex / SIZE_STEP).coerceAtMost(MAX_SIZE)
        val spawn = Cell(size / 2, size / 2)
        val pickupCount = (BASE_PICKUPS + levelIndex).coerceIn(MIN_PICKUPS, MAX_PICKUPS)

        val layout = buildLayout(rng, size, spawn, pickupCount)
        val pickups = placePickups(rng, layout, spawn, pickupCount)

        val initialState = CollectRunState(
            width = size,
            height = size,
            walls = layout.walls,
            pickups = pickups,
            player = CollectRunPlayer(x = spawn.x + 0.5, y = spawn.y + 0.5, intent = CollectRunDirection.NONE),
            tick = 0L,
            growthThresholds = DEFAULT_GROWTH_THRESHOLDS,
            baseAbsorbRadius = DEFAULT_BASE_ABSORB_RADIUS,
            radiusPerLevel = DEFAULT_RADIUS_PER_LEVEL,
            pickupRadius = DEFAULT_PICKUP_RADIUS,
            movePerStep = DEFAULT_MOVE_PER_STEP,
            outcome = Outcome.RUNNING,
        )

        val bare = GameLevel<CollectRunState, CollectRunAction>(
            gameId = CollectRunMode.GAME_ID,
            rulesVersion = CollectRunMode.RULES_VERSION,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = emptyList(),
        )
        val witness = CollectRunWitness.build(bare)
        return bare.copy(witness = witness)
    }

    private fun buildLayout(rng: Random, size: Int, spawn: Cell, pickupCount: Int): Layout {
        var best: Layout? = null
        for (attempt in 0 until MAX_ATTEMPTS) {
            val walls = scatterWalls(rng, size, spawn)
            val reachable = CollectRunPathing.reachable(size, size, walls, spawn)
            val layout = Layout(walls = walls, reachable = reachable)
            if (best == null || reachable.size > best.reachable.size) best = layout
            if (reachable.size >= pickupCount + 1 + MIN_FREE_MARGIN) return layout
        }
        val fallback = best ?: Layout(walls = emptySet(), reachable = CollectRunPathing.reachable(size, size, emptySet(), spawn))
        return if (fallback.reachable.size >= pickupCount + 1) {
            fallback
        } else {
            Layout(walls = emptySet(), reachable = CollectRunPathing.reachable(size, size, emptySet(), spawn))
        }
    }

    private fun scatterWalls(rng: Random, size: Int, spawn: Cell): Set<Cell> {
        val walls = LinkedHashSet<Cell>()
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (kotlin.math.abs(x - spawn.x) <= SPAWN_CLEAR_RADIUS && kotlin.math.abs(y - spawn.y) <= SPAWN_CLEAR_RADIUS) continue
                if (rng.nextDouble() < WALL_PROBABILITY) walls += Cell(x, y)
            }
        }
        return walls
    }

    private fun placePickups(rng: Random, layout: Layout, spawn: Cell, pickupCount: Int): List<CollectRunPickup> {
        val candidates = layout.reachable.filter { it != spawn }
        require(candidates.size >= pickupCount) { "not enough reachable cells for $pickupCount pickups" }
        // Shuffle once with the seeded stream, then take the first N; order ids row-major for stability.
        val chosen = candidates.shuffled(rng).take(pickupCount).sortedWith(compareBy({ it.y }, { it.x }))
        return chosen.mapIndexed { index, cell ->
            CollectRunPickup(id = "p%03d".format(index + 1), x = cell.x + 0.5, y = cell.y + 0.5)
        }
    }

    private fun mixSeed(seed: Long, levelIndex: Int): Long =
        seed xor (levelIndex.toLong() * GOLDEN_RATIO_MIX)

    private data class Layout(val walls: Set<Cell>, val reachable: Set<Cell>)

    companion object {
        const val GAME_ID: String = "collect_run"
        const val GENERATOR_VERSION: Int = 1

        const val BASE_SIZE: Int = 9
        const val MAX_SIZE: Int = 12
        const val SIZE_STEP: Int = 4
        const val BASE_PICKUPS: Int = 4
        const val MIN_PICKUPS: Int = 4
        const val MAX_PICKUPS: Int = 12
        const val WALL_PROBABILITY: Double = 0.12
        const val SPAWN_CLEAR_RADIUS: Int = 1
        const val MIN_FREE_MARGIN: Int = 4
        const val MAX_ATTEMPTS: Int = 40
        const val DEFAULT_MOVE_PER_STEP: Double = 1.0
        const val DEFAULT_BASE_ABSORB_RADIUS: Double = 0.35
        const val DEFAULT_RADIUS_PER_LEVEL: Double = 0.35
        const val DEFAULT_PICKUP_RADIUS: Double = 0.3
        val DEFAULT_GROWTH_THRESHOLDS: List<Int> = listOf(3, 6)

        private const val GOLDEN_RATIO_MIX: Long = -0x61c8864680b583ebL // -(2^64 / phi), wraps deterministically
    }
}
