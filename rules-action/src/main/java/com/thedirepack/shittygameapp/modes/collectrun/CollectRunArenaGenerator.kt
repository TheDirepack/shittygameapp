package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import kotlin.random.Random

/**
 * Smooth 60fps continuous Hole.io-style arena generator for `collect_run`.
 *
 * Uses small per-tick steps (`0.08` cells/tick) and size-gated objects:
 * - Tier 1 (requiredLevel = 1, 1 pt): small props swallowable immediately.
 * - Tier 2 (requiredLevel = 2, 3 pts): medium props unlocked after absorbing 4 objects.
 * - Tier 3 (requiredLevel = 3, 8 pts): large props unlocked after absorbing 9 objects.
 */
class CollectRunArenaGenerator : ModeLevelGenerator<CollectRunState, CollectRunAction> {

    override val id: String = GENERATOR_ID
    override val version: Int = GENERATOR_VERSION

    override fun generate(seed: Long, levelIndex: Int): GameLevel<CollectRunState, CollectRunAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val rng = Random(seed xor (levelIndex.toLong() * GOLDEN_RATIO_MIX) xor ARENA_SALT)
        val size = 12
        val spawn = Cell(size / 2, size / 2)

        val tier1Count = 7 + (levelIndex % 2)
        val tier2Count = 6
        val tier3Count = 4 + minOf(levelIndex / 2, 3)
        val totalPickups = tier1Count + tier2Count + tier3Count

        val walls = buildWalls(rng, size, spawn, totalPickups)
        val reachable = CollectRunPathing.reachable(size, size, walls, spawn).filter { it != spawn }
        val chosen = reachable.shuffled(rng).take(totalPickups)

        val pickups = chosen.mapIndexed { index, cell ->
            val (reqLevel, pts) = when {
                index < tier1Count -> 1 to 1
                index < tier1Count + tier2Count -> 2 to 3
                else -> 3 to 8
            }
            CollectRunPickup(
                id = "obj_%03d".format(index + 1),
                x = cell.x + 0.5,
                y = cell.y + 0.5,
                points = pts,
                requiredLevel = reqLevel,
            )
        }.sortedWith(compareBy({ it.y }, { it.x }))

        val totalPoints = pickups.sumOf { it.points.toLong() }
        val target = ((totalPoints * 70L + 99L) / 100L).coerceAtLeast(10L).coerceAtMost(totalPoints)

        val initialState = CollectRunState(
            width = size,
            height = size,
            walls = walls,
            pickups = pickups,
            player = CollectRunPlayer(x = spawn.x + 0.5, y = spawn.y + 0.5, intent = CollectRunDirection.NONE),
            tick = 0L,
            growthThresholds = listOf(4, 9),
            baseAbsorbRadius = 0.42,
            radiusPerLevel = 0.28,
            pickupRadius = 0.25,
            movePerStep = MOVE_PER_STEP,
            outcome = Outcome.RUNNING,
            objective = CollectRunObjective.TimedScore(target = target, timeLimitTicks = TIME_LIMIT_TICKS),
        )

        return GameLevel(
            gameId = CollectRunMode.GAME_ID,
            rulesVersion = CollectRunMode.RULES_VERSION,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = emptyList(),
        )
    }

    private fun buildWalls(rng: Random, size: Int, spawn: Cell, totalPickups: Int): Set<Cell> {
        for (attempt in 0 until 20) {
            val walls = LinkedHashSet<Cell>()
            for (y in 0 until size) {
                for (x in 0 until size) {
                    if (kotlin.math.abs(x - spawn.x) <= 1 && kotlin.math.abs(y - spawn.y) <= 1) continue
                    if (rng.nextDouble() < 0.08) walls += Cell(x, y)
                }
            }
            val reachable = CollectRunPathing.reachable(size, size, walls, spawn)
            if (reachable.size >= totalPickups + 8) return walls
        }
        return emptySet()
    }

    companion object {
        const val GENERATOR_ID: String = "collect_run_arena"
        const val GENERATOR_VERSION: Int = 1
        const val MOVE_PER_STEP: Double = 0.08
        const val TIME_LIMIT_TICKS: Long = 2700L // 45s at 60Hz
        private const val GOLDEN_RATIO_MIX: Long = -0x61c8864680b583ebL
        private const val ARENA_SALT: Long = 0x4152454E41L
    }
}
