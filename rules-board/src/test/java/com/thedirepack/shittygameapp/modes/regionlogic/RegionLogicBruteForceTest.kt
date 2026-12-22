package com.thedirepack.shittygameapp.modes.regionlogic

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionLogicBruteForceTest {

    /** Independent exhaustive solution counter: no shared code with RegionLogicSolver. */
    private fun bruteForce(cells: List<Int>, limit: Int): Int {
        if (UnitConflicts(cells).isNotEmpty()) return 0
        var count = 0
        val work = cells.toMutableList()
        fun ok(index: Int, value: Int): Boolean {
            val row = index / 4
            val col = index % 4
            for (c in 0 until 4) if (c != col && work[row * 4 + c] == value) return false
            for (r in 0 until 4) if (r != row && work[r * 4 + col] == value) return false
            val br = row / 2 * 2
            val bc = col / 2 * 2
            for (r in br until br + 2) for (c in bc until bc + 2) {
                if ((r != row || c != col) && work[r * 4 + c] == value) return false
            }
            return true
        }
        fun walk(index: Int) {
            if (count >= limit) return
            if (index == 16) { count++; return }
            if (work[index] != 0) { walk(index + 1); return }
            for (value in 1..4) {
                if (!ok(index, value)) continue
                work[index] = value
                walk(index + 1)
                work[index] = 0
                if (count >= limit) return
            }
        }
        walk(0)
        return count
    }

    private fun UnitConflicts(cells: List<Int>): Set<Int> {
        val result = mutableSetOf<Int>()
        fun scan(indices: List<Int>) {
            val nonZero = indices.filter { cells[it] != 0 }
            for (i in nonZero.indices) for (j in i + 1 until nonZero.size) {
                if (cells[nonZero[i]] == cells[nonZero[j]]) {
                    result += nonZero[i]; result += nonZero[j]
                }
            }
        }
        for (r in 0 until 4) scan((0 until 4).map { r * 4 + it })
        for (c in 0 until 4) scan((0 until 4).map { it * 4 + c })
        for (br in 0 until 4 step 2) for (bc in 0 until 4 step 2) {
            scan((0 until 2).flatMap { r -> (0 until 2).map { (br + r) * 4 + bc + it } })
        }
        return result
    }

    @Test
    fun `solver counts match brute force`() {
        val rng = java.util.Random(4242L)
        var checked = 0
        var withSolutions = 0
        repeat(3000) {
            val grid = MutableList(16) { 0 }
            val density = 4 + rng.nextInt(9)
            for (c in (0 until 16).shuffled(rng).take(density)) grid[c] = 1 + rng.nextInt(4)
            for (limit in 1..3) {
                val expected = bruteForce(grid, limit)
                val actual = RegionLogicSolver.countSolutions(grid, limit)
                assertEquals("grid=$grid limit=$limit", expected, actual)
            }
            val unlimited = bruteForce(grid, 1000)
            if (unlimited > 0) withSolutions++
            val solved = RegionLogicSolver.solve(grid)
            if (unlimited > 0) {
                assertTrue("solve must find a solution for $grid", solved != null)
                assertTrue("solve must solve $grid", RegionLogicConstraints.isSolved(solved!!))
                grid.forEachIndexed { index, value ->
                    if (value != 0) assertEquals("clue mismatch at $index", value, solved[index])
                }
            } else {
                assertTrue("solve must fail for $grid", solved == null)
            }
            checked++
        }
        assertTrue("some boards had solutions", withSolutions > 50)
    }

    @Test
    fun `solution counting stops at the limit`() {
        for (limit in 1..5) {
            val empty = List(16) { 0 }
            assertEquals(limit, RegionLogicSolver.countSolutions(empty, limit))
        }
    }

    @Test
    fun `conflicts and peers match an independent scan`() {
        val rng = java.util.Random(99L)
        repeat(2000) {
            val grid = MutableList(16) { 0 }
            for (c in 0 until 16) grid[c] = if (rng.nextInt(3) == 0) 1 + rng.nextInt(4) else 0
            assertEquals(UnitConflicts(grid).toSet(), RegionLogicConstraints.conflicts(grid))
            for (i in 0 until 16) assertEquals(7, RegionLogicConstraints.peers(i).size)
        }
    }

    @Test
    fun `generated puzzles are unique and their witnesses win`() {
        val puzzles = mutableSetOf<List<Int>>()
        for (levelIndex in 0..11) {
            for (seed in 1..120L) {
                val level = RegionLogicGenerator().generate(seed, levelIndex)
                val cells = level.initialState.cells
                assertEquals("exactly one solution: seed=$seed levelIndex=$levelIndex",
                    1, RegionLogicSolver.countSolutions(cells, limit = 2))
                assertTrue(level.initialState.conflicts.isEmpty())
                assertEquals(cells.indices.filter { cells[it] != 0 }.toSet(), level.initialState.clues)
                val controller = RegionLogicMode().create(level, null)
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(
                            "witness must be accepted: $step",
                            controller.dispatch(step.action).accepted,
                        )
                        GameWitnessStep.Work -> controller.step()
                    }
                }
                assertEquals("witness must win", Outcome.WON, controller.state.outcome)
                assertEquals(level, RegionLogicGenerator().generate(seed, levelIndex))
                puzzles.add(cells)
            }
        }
        assertTrue("puzzles must vary", puzzles.size > 100)
    }

    @Test
    fun `rejections are ordered and never mutate`() {
        fun levelOf(state: RegionLogicState) = GameLevel<RegionLogicState, RegionLogicAction>(
            gameId = "region_logic",
            rulesVersion = 1,
            generatorId = "region_logic",
            generatorVersion = 1,
            seed = 1L,
            levelIndex = 0,
            initialState = state,
            witness = emptyList(),
        )
        val empty = RegionLogicState(cells = List(16) { 0 }, clues = emptySet())
        val clue = RegionLogicState(cells = MutableList(16) { 0 }.also { it[0] = 3 }, clues = setOf(0))
        val conflict = RegionLogicState(
            cells = MutableList(16) { 0 }.also { it[0] = 2; it[1] = 2 },
            clues = emptySet(),
        )
        val controller = RegionLogicMode().create(levelOf(empty), null)
        val clueController = RegionLogicMode().create(levelOf(clue), null)
        val conflictController = RegionLogicMode().create(levelOf(conflict), null)
        val cases = listOf(
            Triple(RegionLogicAction.Assign(-1, 0, 99), "OUT_OF_BOUNDS", clueController),
            Triple(RegionLogicAction.Assign(0, 4, 99), "OUT_OF_BOUNDS", clueController),
            Triple(RegionLogicAction.Assign(1, 0, 0), "INVALID_VALUE", controller),
            Triple(RegionLogicAction.Assign(1, 0, 5), "INVALID_VALUE", controller),
            Triple(RegionLogicAction.Assign(1, 0, -3), "INVALID_VALUE", controller),
            Triple(RegionLogicAction.Assign(0, 0, 4), "CLUE_CELL", clueController),
            Triple(RegionLogicAction.Clear(0, 0), "CLUE_CELL", clueController),
            Triple(RegionLogicAction.Clear(-2, 0), "OUT_OF_BOUNDS", clueController),
        )
        for ((action, expected, ctrl) in cases) {
            val before = ctrl.state
            val result = ctrl.dispatch(action)
            assertEquals("action=$action", false, result.accepted)
            assertEquals("action=$action", expected, result.rejectionCode)
            assertTrue("action=$action must not mutate", before === result.state)
        }
        assertEquals(setOf(0, 1), conflictController.state.conflicts)
        val assigned = conflictController.dispatch(RegionLogicAction.Assign(0, 3, 2))
        assertTrue(assigned.accepted)
        assertEquals(setOf(0, 1, 3), assigned.state.conflicts)
        // terminal boundary
        val won = empty.copy(outcome = Outcome.WON)
        val wonController = RegionLogicMode().create(levelOf(empty), won)
        val afterWin = wonController.dispatch(RegionLogicAction.Assign(0, 0, 1))
        assertTrue(!afterWin.accepted)
        assertEquals("GAME_FINISHED", afterWin.rejectionCode)
        assertTrue(won === afterWin.state)
        assertTrue(wonController.step().changes.isEmpty())
    }

    @Test
    fun `restoring mid witness continues identically`() {
        for (seed in 1..40L) {
            val level = RegionLogicGenerator().generate(seed, (seed % 5).toInt())
            val actions = level.witness.map { it as GameWitnessStep.Action }
            val split = actions.size / 2
            val original = RegionLogicMode().create(level, null)
            for (step in actions.take(split)) assertTrue(original.dispatch(step.action).accepted)
            val snapshot = original.state
            val restored = RegionLogicMode().create(level, snapshot)
            assertTrue("restore must reuse the state verbatim", snapshot === restored.state)
            for (step in actions.drop(split)) {
                val a = original.dispatch(step.action)
                val b = restored.dispatch(step.action)
                assertEquals(a.accepted, b.accepted)
                assertTrue(b.accepted)
                assertEquals(a.state, b.state)
            }
            assertEquals(Outcome.WON, original.state.outcome)
            assertEquals(Outcome.WON, restored.state.outcome)
        }
    }
}
