package com.thedirepack.shittygameapp.modes.connectpairs

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import java.util.Random

/**
 * Deterministic generator for connect_pairs.
 *
 * Algorithm: choose a bounded board size from [levelIndex], place a seeded set of walls
 * that always leaves the free cells 4-connected, then grow seeded self-avoiding walks
 * over the free cells in a seeded order. Every walk of length >= 2 becomes one pair: its
 * first and last cells are derived as the pair's endpoints and its cells become the
 * required cells. Walks that get stuck on a single cell stay as free, non-required
 * cells. The witness replays each solution path through the real controller in pair
 * order, so every generated level is winnable by construction.
 *
 * Determinism: the same (seed, levelIndex) always yields the same level. Randomness is a
 * local [Random] seeded from a splitmix64-style mix of both (plus a bounded retry salt
 * that exists only as a safety net), never platform-global.
 */
class ConnectPairsGenerator : ModeLevelGenerator<ConnectPairsState, ConnectPairsAction> {
    override val id: String = "connect_pairs"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<ConnectPairsState, ConnectPairsAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        var attempt = 0
        while (true) {
            val rng = Random(mixSeed(seed, levelIndex, attempt))
            val layout = generateLayout(rng, levelIndex)
            if (layout.solutionPaths.isNotEmpty()) {
                return assembleLevel(layout, seed, levelIndex)
            }
            attempt++
            check(attempt < MAX_ATTEMPTS) { "connect_pairs generator failed to place any pair" }
        }
    }

    private fun generateLayout(rng: Random, levelIndex: Int): BoardLayout {
        val size = MIN_SIZE + (levelIndex % SIZE_VARIANTS)
        val blocked = placeWalls(size, size, rng)
        val solutionPaths = growSolution(size, size, blocked, rng)
        return BoardLayout(
            width = size,
            height = size,
            blockedCells = blocked,
            solutionPaths = solutionPaths,
        )
    }

    /**
     * Places walls in a seeded order, keeping a wall only while the remaining free cells
     * stay 4-connected and the free-cell count stays above the minimum.
     */
    private fun placeWalls(width: Int, height: Int, rng: Random): Set<Int> {
        val cellCount = width * height
        val targetWalls = cellCount / WALL_DIVISOR
        val minFree = width * MIN_FREE_ROWS
        val blocked = mutableSetOf<Int>()
        var freeCount = cellCount
        for (cell in (0 until cellCount).shuffled(rng)) {
            if (blocked.size >= targetWalls) break
            if (freeCount - 1 < minFree) break
            blocked += cell
            freeCount -= 1
            if (!isFreeRegionConnected(width, height, blocked)) {
                blocked -= cell
                freeCount += 1
            }
        }
        return blocked.toSet()
    }

    private fun isFreeRegionConnected(width: Int, height: Int, blocked: Set<Int>): Boolean {
        val cellCount = width * height
        val freeCount = cellCount - blocked.size
        if (freeCount <= 1) return true
        val start = (0 until cellCount).first { it !in blocked }
        val seen = mutableSetOf(start)
        val queue = ArrayDeque(listOf(start))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            for (next in ConnectPairsRules.neighbors(width, height, cell)) {
                if (next in blocked || next in seen) continue
                seen += next
                queue += next
            }
        }
        return seen.size == freeCount
    }

    /**
     * Grows self-avoiding walks over the free cells in a seeded order. Walks are grown
     * against a shared covered set, so the returned paths are pairwise disjoint.
     */
    private fun growSolution(
        width: Int,
        height: Int,
        blocked: Set<Int>,
        rng: Random,
    ): List<List<Int>> {
        val cellCount = width * height
        val covered = mutableSetOf<Int>()
        val paths = mutableListOf<List<Int>>()
        for (start in (0 until cellCount).filter { it !in blocked }.shuffled(rng)) {
            if (start in covered) continue
            val path = growWalk(width, height, blocked, covered, start, rng)
            covered += path
            if (path.size >= 2) paths += path
        }
        return paths
    }

    private fun growWalk(
        width: Int,
        height: Int,
        blocked: Set<Int>,
        covered: Set<Int>,
        start: Int,
        rng: Random,
    ): List<Int> {
        val path = mutableListOf(start)
        val visited = mutableSetOf(start)
        var current = start
        while (true) {
            val candidates = ConnectPairsRules.neighbors(width, height, current)
                .filter { it !in blocked && it !in covered && it !in visited }
            if (candidates.isEmpty()) break
            current = candidates[rng.nextInt(candidates.size)]
            path += current
            visited += current
        }
        return path
    }

    private fun assembleLevel(
        layout: BoardLayout,
        seed: Long,
        levelIndex: Int,
    ): GameLevel<ConnectPairsState, ConnectPairsAction> {
        val endpoints = mutableMapOf<Int, Int>()
        layout.solutionPaths.forEachIndexed { pairId, path ->
            endpoints[path.first()] = pairId
            endpoints[path.last()] = pairId
        }
        val requiredCells = layout.solutionPaths.flatten().toSet()
        val initialState = ConnectPairsState(
            width = layout.width,
            height = layout.height,
            blockedCells = layout.blockedCells,
            endpoints = endpoints,
            requiredCells = requiredCells,
        )
        val witness = layout.solutionPaths.flatMapIndexed { pairId, path ->
            path.map { cell -> GameWitnessStep.Action(ConnectPairsAction.Draw(pairId, cell)) }
        }
        return GameLevel(
            gameId = id,
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = witness,
        )
    }

    private fun mixSeed(seed: Long, levelIndex: Int, attempt: Int): Long {
        var z = seed +
            levelIndex.toLong() * SPLITMIX_GAMMA +
            attempt.toLong() * RETRY_SALT
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return z xor (z ushr 31)
    }

    private companion object {
        const val MIN_SIZE = 5
        const val SIZE_VARIANTS = 3
        const val WALL_DIVISOR = 8
        const val MIN_FREE_ROWS = 2
        const val MAX_ATTEMPTS = 16

        // 0x9E3779B97F4A7C15 wrapped to a signed Long.
        const val SPLITMIX_GAMMA: Long = -7046029254386353131L

        // 0x2545F4914F6CDD1D, an odd Weyl-sequence constant for the bounded retry salt.
        const val RETRY_SALT: Long = 2685821657736338717L
    }
}

/** Intermediate result of the seeded layout pass, before endpoints are derived. */
private data class BoardLayout(
    val width: Int,
    val height: Int,
    val blockedCells: Set<Int>,
    val solutionPaths: List<List<Int>>,
)
