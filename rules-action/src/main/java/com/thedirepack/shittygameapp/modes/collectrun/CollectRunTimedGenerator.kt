package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import kotlin.random.Random

/**
 * Deterministic timed-score generator for `collect_run`.
 *
 * Produces reachable boards with tiered pickups (`1`, `2`, `5` points) and a
 * `TimedScore` objective whose point target (~70% of total points) and logical-step
 * deadline are calibrated against a verified controller replay witness.
 */
class CollectRunTimedGenerator : ModeLevelGenerator<CollectRunState, CollectRunAction> {

    override val id: String = GENERATOR_ID
    override val version: Int = GENERATOR_VERSION

    override fun generate(seed: Long, levelIndex: Int): GameLevel<CollectRunState, CollectRunAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val rng = Random(mixSeed(seed, levelIndex))
        val size = (CollectRunGenerator.BASE_SIZE + levelIndex / CollectRunGenerator.SIZE_STEP)
            .coerceAtMost(CollectRunGenerator.MAX_SIZE)
        val spawn = Cell(size / 2, size / 2)
        val pickupCount = BASE_PICKUPS + minOf(levelIndex, CollectRunGenerator.MAX_PICKUPS - BASE_PICKUPS)

        val layout = buildLayout(rng, size, spawn, pickupCount)
        val pickups = placePickups(rng, layout, spawn, pickupCount)
        val totalPoints = pickups.sumOf { it.points.toLong() }
        val target = ((totalPoints * TARGET_PERCENT + 99L) / 100L)
            .coerceAtLeast(1L)
            .coerceAtMost(totalPoints)

        val provisionalState = CollectRunState(
            width = size,
            height = size,
            walls = layout.walls,
            pickups = pickups,
            player = CollectRunPlayer(x = spawn.x + 0.5, y = spawn.y + 0.5, intent = CollectRunDirection.NONE),
            tick = 0L,
            growthThresholds = CollectRunGenerator.DEFAULT_GROWTH_THRESHOLDS,
            baseAbsorbRadius = CollectRunGenerator.DEFAULT_BASE_ABSORB_RADIUS,
            radiusPerLevel = CollectRunGenerator.DEFAULT_RADIUS_PER_LEVEL,
            pickupRadius = CollectRunGenerator.DEFAULT_PICKUP_RADIUS,
            movePerStep = CollectRunGenerator.DEFAULT_MOVE_PER_STEP,
            outcome = Outcome.RUNNING,
            objective = CollectRunObjective.TimedScore(target = target, timeLimitTicks = PROVISIONAL_TIME_LIMIT),
        )

        val provisionalLevel = GameLevel<CollectRunState, CollectRunAction>(
            gameId = CollectRunMode.GAME_ID,
            rulesVersion = CollectRunMode.RULES_VERSION,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = provisionalState,
            witness = emptyList(),
        )
        val provisionalWitness = CollectRunWitness.build(provisionalLevel)
        val workTicks = provisionalWitness.count { it == GameWitnessStep.Work }.toLong()
        val timeLimitTicks = maxOf(workTicks + MIN_SLACK_TICKS, (workTicks * TIME_BUDGET_PERCENT) / 100L)

        val finalState = provisionalState.copy(
            objective = CollectRunObjective.TimedScore(target = target, timeLimitTicks = timeLimitTicks),
        )
        val finalBare = provisionalLevel.copy(initialState = finalState)
        val witness = CollectRunWitness.build(finalBare)
        val level = finalBare.copy(witness = witness)
        verifyWitness(level)
        return level
    }

    private fun verifyWitness(level: GameLevel<CollectRunState, CollectRunAction>) {
        val controller = CollectRunController(level)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> check(controller.dispatch(step.action).accepted)
                GameWitnessStep.Work -> controller.step()
            }
        }
        check(controller.state.outcome == Outcome.WON) {
            "timed witness did not win for seed=${level.seed} levelIndex=${level.levelIndex}"
        }
    }

    private fun buildLayout(rng: Random, size: Int, spawn: Cell, pickupCount: Int): Layout {
        var best: Layout? = null
        for (attempt in 0 until CollectRunGenerator.MAX_ATTEMPTS) {
            val walls = scatterWalls(rng, size, spawn)
            val reachable = CollectRunPathing.reachable(size, size, walls, spawn)
            val layout = Layout(walls = walls, reachable = reachable)
            if (best == null || reachable.size > best.reachable.size) best = layout
            if (reachable.size >= pickupCount + 1 + CollectRunGenerator.MIN_FREE_MARGIN) return layout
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
                if (kotlin.math.abs(x - spawn.x) <= CollectRunGenerator.SPAWN_CLEAR_RADIUS &&
                    kotlin.math.abs(y - spawn.y) <= CollectRunGenerator.SPAWN_CLEAR_RADIUS
                ) {
                    continue
                }
                if (rng.nextDouble() < CollectRunGenerator.WALL_PROBABILITY) walls += Cell(x, y)
            }
        }
        return walls
    }

    private fun placePickups(rng: Random, layout: Layout, spawn: Cell, pickupCount: Int): List<CollectRunPickup> {
        val candidates = layout.reachable.filter { it != spawn }
        require(candidates.size >= pickupCount) { "not enough reachable cells for $pickupCount pickups" }
        val chosen = candidates.shuffled(rng).take(pickupCount).sortedWith(compareBy({ it.y }, { it.x }))
        return chosen.mapIndexed { index, cell ->
            val points = when (rng.nextInt(10)) {
                0 -> 5
                in 1..3 -> 2
                else -> 1
            }
            CollectRunPickup(
                id = "p%03d".format(index + 1),
                x = cell.x + 0.5,
                y = cell.y + 0.5,
                points = points,
            )
        }
    }

    private fun mixSeed(seed: Long, levelIndex: Int): Long =
        seed xor (levelIndex.toLong() * GOLDEN_RATIO_MIX) xor TIMED_SALT

    private data class Layout(val walls: Set<Cell>, val reachable: Set<Cell>)

    companion object {
        const val GENERATOR_ID: String = "collect_run_timed"
        const val GENERATOR_VERSION: Int = 1
        private const val BASE_PICKUPS = 6
        private const val TARGET_PERCENT = 70L
        private const val MIN_SLACK_TICKS = 35L
        private const val TIME_BUDGET_PERCENT = 220L
        private const val PROVISIONAL_TIME_LIMIT = 1_000_000L
        private const val GOLDEN_RATIO_MIX: Long = -0x61c8864680b583ebL
        private const val TIMED_SALT: Long = 0x54494D4544L
    }
}
