package com.thedirepack.shittygameapp.modes.regionlogic

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionLogicControllerTest {

    private fun emptyCells(): List<Int> = List(16) { 0 }

    /** A nearly solved, consistent board: only index 15 is missing (value 1). */
    private fun nearlySolvedCells(): List<Int> = listOf(
        1, 2, 3, 4,
        3, 4, 1, 2,
        2, 1, 4, 3,
        4, 3, 2, 0,
    )

    private fun state(
        cells: List<Int> = emptyCells(),
        clues: Set<Int> = emptySet(),
        outcome: Outcome = Outcome.RUNNING,
    ) = RegionLogicState(cells = cells, clues = clues, outcome = outcome)

    private fun level(initial: RegionLogicState): GameLevel<RegionLogicState, RegionLogicAction> =
        GameLevel(
            gameId = "region_logic",
            rulesVersion = 1,
            generatorId = "region_logic",
            generatorVersion = 1,
            seed = 42L,
            levelIndex = 0,
            initialState = initial,
            witness = emptyList(),
        )

    @Test
    fun `assigning a legal value fills the cell`() {
        val controller = RegionLogicMode().create(level(state()), null)
        val result = controller.dispatch(RegionLogicAction.Assign(0, 0, 3))
        assertTrue(result.accepted)
        assertEquals(3, result.state.cells[0])
        assertEquals(Outcome.RUNNING, result.state.outcome)
        assertEquals(1, result.state.movesMade)
    }

    @Test
    fun `assigning zero is rejected and leaves state unchanged`() {
        val controller = RegionLogicMode().create(level(state()), null)
        val before = controller.state
        val result = controller.dispatch(RegionLogicAction.Assign(0, 0, 0))
        assertEquals(false, result.accepted)
        assertEquals("INVALID_VALUE", result.rejectionCode)
        assertSame(before, result.state)
    }

    @Test
    fun `assigning a value above four is rejected and leaves state unchanged`() {
        val controller = RegionLogicMode().create(level(state()), null)
        val before = controller.state
        val result = controller.dispatch(RegionLogicAction.Assign(0, 0, 5))
        assertEquals(false, result.accepted)
        assertEquals("INVALID_VALUE", result.rejectionCode)
        assertSame(before, result.state)
    }

    @Test
    fun `out of bounds assignments are rejected and leave state unchanged`() {
        val controller = RegionLogicMode().create(level(state()), null)
        for ((r, c) in listOf(-1 to 0, 0 to -1, 4 to 0, 0 to 4)) {
            val before = controller.state
            val result = controller.dispatch(RegionLogicAction.Assign(r, c, 1))
            assertEquals(false, result.accepted)
            assertEquals("OUT_OF_BOUNDS", result.rejectionCode)
            assertSame(before, result.state)
        }
    }

    @Test
    fun `clue cells are immutable`() {
        val cells = emptyCells().toMutableList().also { it[5] = 2 }
        val controller = RegionLogicMode().create(level(state(cells = cells, clues = setOf(5))), null)
        val before = controller.state
        val assign = controller.dispatch(RegionLogicAction.Assign(1, 1, 3))
        assertEquals(false, assign.accepted)
        assertEquals("CLUE_CELL", assign.rejectionCode)
        assertSame(before, assign.state)
        val clear = controller.dispatch(RegionLogicAction.Clear(1, 1))
        assertEquals(false, clear.accepted)
        assertEquals("CLUE_CELL", clear.rejectionCode)
        assertSame(before, clear.state)
    }

    @Test
    fun `conflicting values are recorded without corrupting the state`() {
        val cells = emptyCells().toMutableList().also { it[0] = 2; it[1] = 2 }
        val controller = RegionLogicMode().create(level(state(cells = cells)), null)
        assertEquals(setOf(0, 1), controller.state.conflicts)
        // Assigning a fresh conflicting value is still recorded, not rejected.
        val result = controller.dispatch(RegionLogicAction.Assign(0, 2, 2))
        assertTrue(result.accepted)
        assertEquals(setOf(0, 1, 2), result.state.conflicts)
        assertEquals(2, result.state.cells[2])
    }

    @Test
    fun `row conflict clears once the offending cell is cleared`() {
        val cells = emptyCells().toMutableList().also { it[0] = 4; it[3] = 4 }
        val controller = RegionLogicMode().create(level(state(cells = cells)), null)
        assertEquals(setOf(0, 3), controller.state.conflicts)
        val cleared = controller.dispatch(RegionLogicAction.Clear(0, 3))
        assertTrue(cleared.accepted)
        assertEquals(emptySet<Int>(), cleared.state.conflicts)
    }

    @Test
    fun `column and box conflicts are detected`() {
        val columnConflict = state(cells = emptyCells().toMutableList().also { it[0] = 1; it[8] = 1 })
        assertEquals(setOf(0, 8), columnConflict.conflicts)
        val boxConflict = state(cells = emptyCells().toMutableList().also { it[0] = 1; it[5] = 1 })
        assertEquals(setOf(0, 5), boxConflict.conflicts)
        // Same value in different row, column and box is not a conflict.
        val fine = state(cells = emptyCells().toMutableList().also { it[0] = 1; it[10] = 1 })
        assertEquals(emptySet<Int>(), fine.conflicts)
    }

    @Test
    fun `clearing a cell with the same value twice is idempotent`() {
        val cells = emptyCells().toMutableList().also { it[2] = 3 }
        val controller = RegionLogicMode().create(level(state(cells = cells)), null)
        val first = controller.dispatch(RegionLogicAction.Clear(0, 2))
        assertTrue(first.accepted)
        assertEquals(0, first.state.cells[2])
        val second = controller.dispatch(RegionLogicAction.Clear(0, 2))
        assertTrue(second.accepted)
        assertEquals(0, second.state.cells[2])
    }

    @Test
    fun `win is detected when the final cell is assigned without conflicts`() {
        val cells = nearlySolvedCells()
        val clues = cells.indices.filter { cells[it] != 0 }.toSet()
        val controller = RegionLogicMode().create(level(state(cells = cells, clues = clues)), null)
        assertEquals(Outcome.RUNNING, controller.state.outcome)
        val result = controller.dispatch(RegionLogicAction.Assign(3, 3, 1))
        assertTrue(result.accepted)
        assertEquals(Outcome.WON, result.state.outcome)
    }

    @Test
    fun `a complete grid with a conflict is not a win, and healing it wins`() {
        // Solved board but with cell (3,3) wrong to create a conflict, then fix it.
        val wrong = listOf(
            1, 2, 3, 4,
            3, 4, 1, 2,
            2, 1, 4, 3,
            4, 3, 2, 3,
        )
        val controller = RegionLogicMode().create(level(state(cells = wrong)), null)
        assertEquals(Outcome.RUNNING, controller.state.outcome)
        assertTrue(controller.state.conflicts.isNotEmpty())
        val healed = controller.dispatch(RegionLogicAction.Assign(3, 3, 1))
        assertTrue(healed.accepted)
        assertEquals(emptySet<Int>(), healed.state.conflicts)
        assertEquals(Outcome.WON, healed.state.outcome)
    }

    @Test
    fun `terminal states reject new actions without mutation`() {
        val cells = nearlySolvedCells().toMutableList().also { it[15] = 1 }
        val terminal = state(cells = cells, outcome = Outcome.WON)
        val controller = RegionLogicMode().create(level(state()), terminal)
        val result = controller.dispatch(RegionLogicAction.Assign(0, 0, 1))
        assertEquals(false, result.accepted)
        assertEquals("GAME_FINISHED", result.rejectionCode)
        assertSame(controller.state, result.state)
        assertTrue(controller.step().changes.isEmpty())
        assertSame(controller.state, controller.step().state)
    }

    @Test
    fun `restore preserves a terminal outcome verbatim without recomputing it`() {
        // Deliberately inconsistent restored state: incomplete grid but WON outcome.
        val restored = state(cells = emptyCells(), outcome = Outcome.WON)
        val controller = RegionLogicMode().create(level(state()), restored)
        assertEquals(Outcome.WON, controller.state.outcome)
        val result = controller.dispatch(RegionLogicAction.Assign(0, 0, 1))
        assertEquals(false, result.accepted)
        assertEquals("GAME_FINISHED", result.rejectionCode)
    }

    @Test
    fun `restore preserves an in-progress game exactly`() {
        val cells = nearlySolvedCells()
        val clues = cells.indices.filter { cells[it] != 0 }.toSet()
        val midGame = RegionLogicState(cells = cells, clues = clues, movesMade = 7)
        val controller = RegionLogicMode().create(level(midGame), restoredState = midGame)
        assertSame(midGame, controller.state)
        assertEquals(7, controller.state.movesMade)
        val result = controller.dispatch(RegionLogicAction.Assign(3, 3, 1))
        assertTrue(result.accepted)
        assertEquals(Outcome.WON, result.state.outcome)
        assertEquals(8, result.state.movesMade)
    }

    @Test
    fun `step is a documented no-op for this fully discrete game`() {
        val controller = RegionLogicMode().create(level(state(cells = nearlySolvedCells())), null)
        val before = controller.state
        val step = controller.step()
        assertEquals(emptyList<RegionLogicChange>(), step.changes)
        assertSame(before, step.state)
    }

    @Test
    fun `witness actions from a generated level win through the real controller`() {
        val generator = RegionLogicGenerator()
        val level = generator.generate(seed = 7L, levelIndex = 0)
        val controller = RegionLogicMode().create(level, null)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue("witness action must be accepted: $step", result.accepted)
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        assertEquals(Outcome.WON, controller.state.outcome)
    }
}
