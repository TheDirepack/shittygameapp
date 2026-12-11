package com.thedirepack.shittygameapp.modes.regionlogic

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import java.util.Random

/**
 * Deterministic generator for the 4x4 region-logic puzzle.
 *
 * Algorithm: build the canonical base solution, apply seeded digit/row/band/column/stack
 * permutations to obtain a random solved grid, then remove clues one at a time in a seeded
 * random order, keeping a removal only while the puzzle still has exactly one solution
 * (bounded [RegionLogicSolver.countSolutions] with limit 2). Every removal is checked, so
 * the emitted puzzle is always uniquely solvable and the witness (assigning the known
 * solution to the remaining cells in row-major order) always wins through the real
 * controller.
 *
 * Determinism: the same (seed, levelIndex) always yields the same level. Randomness is a
 * local [Random] seeded from a splitmix64-style mix of both, never platform-global.
 */
class RegionLogicGenerator : ModeLevelGenerator<RegionLogicState, RegionLogicAction> {
    override val id: String = "region_logic"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<RegionLogicState, RegionLogicAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val rng = Random(mixSeed(seed, levelIndex))
        val solution = solvedGrid(rng)
        check(RegionLogicConstraints.isSolved(solution)) { "generator produced an unsolved grid" }
        val puzzle = removeClues(solution, rng)
        val clues = puzzle.indices.filter { puzzle[it] != 0 }.toSet()
        val initialState = RegionLogicState(cells = puzzle, clues = clues)
        val witness = solution.indices
            .filter { puzzle[it] == 0 }
            .map { index ->
                GameWitnessStep.Action(
                    RegionLogicAction.Assign(
                        row = index / REGION_LOGIC_SIZE,
                        col = index % REGION_LOGIC_SIZE,
                        value = solution[index],
                    ),
                )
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

    private fun mixSeed(seed: Long, levelIndex: Int): Long {
        // splitmix64 mixing; hex constants written as signed 64-bit literals.
        var z = seed + levelIndex.toLong() * -7046029254386353131L + -7046029254386353131L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    /** Base 4x4 pattern: value = (base*(row mod base) + row/base + col) mod n + 1 for base = 2. */
    private fun baseSolution(): List<Int> {
        val n = REGION_LOGIC_SIZE
        val base = REGION_LOGIC_BOX
        return List(REGION_LOGIC_CELLS) { index ->
            val row = index / n
            val col = index % n
            (base * (row % base) + row / base + col) % n + 1
        }
    }

    private fun solvedGrid(rng: Random): List<Int> {
        val n = REGION_LOGIC_SIZE
        val base = REGION_LOGIC_BOX
        var grid = baseSolution().toMutableList()

        fun shuffleBandRows() {
            // Shuffle rows within each band of `base` rows.
            for (bandStart in 0 until n step base) {
                val rows = (bandStart until bandStart + base).toList().shuffled(rng)
                val copy = grid.toList()
                for ((offset, sourceRow) in rows.withIndex()) {
                    val targetRow = bandStart + offset
                    for (col in 0 until n) {
                        grid[regionLogicIndex(targetRow, col)] = copy[regionLogicIndex(sourceRow, col)]
                    }
                }
            }
        }

        fun shuffleBands() {
            val bands = (0 until n step base).map { it }.shuffled(rng)
            val copy = grid.toList()
            for ((offset, sourceBand) in bands.withIndex()) {
                val targetBand = offset * base
                for (r in 0 until base) {
                    for (col in 0 until n) {
                        grid[regionLogicIndex(targetBand + r, col)] =
                            copy[regionLogicIndex(sourceBand + r, col)]
                    }
                }
            }
        }

        fun transpose() {
            val copy = grid.toList()
            for (row in 0 until n) {
                for (col in 0 until n) {
                    grid[regionLogicIndex(row, col)] = copy[regionLogicIndex(col, row)]
                }
            }
        }

        fun permuteDigits() {
            val map = (1..n).shuffled(rng)
            grid = grid.map { if (it == 0) 0 else map[it - 1] }.toMutableList()
        }

        // Transposing converts column permutations into the equivalent row machinery.
        shuffleBandRows()
        shuffleBands()
        transpose()
        shuffleBandRows()
        shuffleBands()
        transpose()
        permuteDigits()
        return grid
    }

    /**
     * Removes clues in seeded random order, keeping a removal only while the puzzle keeps a
     * unique solution. Each cell is tried at most once, so the solver runs are bounded.
     */
    private fun removeClues(solution: List<Int>, rng: Random): List<Int> {
        val puzzle = solution.toMutableList()
        val order = solution.indices.shuffled(rng)
        for (index in order) {
            val backup = puzzle[index]
            puzzle[index] = 0
            if (RegionLogicSolver.countSolutions(puzzle, limit = 2) != 1) {
                puzzle[index] = backup
            }
        }
        return puzzle
    }
}
