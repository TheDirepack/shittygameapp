package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeDropControllerTest {

    /** Row-major 4x4 grid with [values] in row 0 and zeros elsewhere. */
    private fun row(vararg values: Int): List<Int> {
        val grid = MutableList(16) { 0 }
        values.forEachIndexed { index, value -> grid[index] = value }
        return grid
    }

    private fun controller(grid: List<Int>, score: Long = 0): MergeDropController =
        mergeDropController(grid, score)

    @Test
    fun `two two two two sliding left merges into two fours with score eight`() {
        val controller = controller(row(2, 2, 2, 2))
        val before = controller.state
        val result = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertTrue(result.accepted)
        assertEquals(8L, result.state.score)
        // Every original tile was consumed by the two merges; one spawn remains.
        assertEquals(3, result.state.board.items.size)
        assertTrue(result.state.rng != before.rng)
        // Outputs and spawn keep canonical fresh ids; the spawn may land anywhere empty.
        val tiles = result.state.board.items.associateBy { it.id }
        assertEquals(setOf("t5", "t6", "t7"), tiles.keys)
        assertEquals(4, tiles.getValue("t5").value)
        assertEquals(GridPosition(0, 0), tiles.getValue("t5").cells.single())
        assertEquals(4, tiles.getValue("t6").value)
        assertEquals(GridPosition(0, 1), tiles.getValue("t6").cells.single())
        assertTrue(tiles.getValue("t7").value == 2 || tiles.getValue("t7").value == 4)
    }

    @Test
    fun `each equal adjacent pair merges at most once per action`() {
        val controller = controller(row(4, 4, 4))
        val result = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertTrue(result.accepted)
        assertEquals(8L, result.state.score)
        val slid = controller.lastChanges.single() as MergeDropChange.Slid
        assertEquals(1, slid.mergeOutputs.size)
        assertEquals(1, slid.moved.size)
        // Output 8 at the wall; the surviving 4 slides next to it; spawn anywhere empty.
        val tiles = result.state.board.items.associateBy { it.id }
        assertEquals(8, tiles.getValue("t4").value)
        assertEquals(GridPosition(0, 0), tiles.getValue("t4").cells.single())
        assertEquals(4, tiles.getValue("t3").value)
        assertEquals(GridPosition(0, 1), tiles.getValue("t3").cells.single())
    }

    @Test
    fun `sliding toward a wall with no merge is a rejected no-op`() {
        val controller = controller(row(2))
        val before = controller.state
        val left = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertFalse(left.accepted)
        assertEquals(MergeDropRejection.NO_EFFECT, left.rejectionCode)
        assertSame(before, left.state)
        val up = controller.dispatch(MergeDropAction.Slide(DropDirection.UP))
        assertFalse(up.accepted)
        assertEquals(MergeDropRejection.NO_EFFECT, up.rejectionCode)
        assertSame(before, up.state)
    }

    @Test
    fun `slide that only compacts is accepted, moves tiles, spawns and scores nothing`() {
        val controller = controller(row(2, 0, 4))
        val result = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertTrue(result.accepted)
        assertEquals(0L, result.state.score)
        val slid = controller.lastChanges.single() as MergeDropChange.Slid
        assertEquals(DropDirection.LEFT, slid.direction)
        assertEquals(0L, slid.scoreGained)
        assertNotNull(slid.spawned)
        assertEquals(1, slid.moved.size)
        assertEquals("t2", slid.moved[0].itemId)
        assertEquals(setOf(GridPosition(0, 2)), slid.moved[0].fromCells)
        assertEquals(setOf(GridPosition(0, 1)), slid.moved[0].toCells)
        // Survivors keep their ids and positions; the spawn takes an empty cell.
        val tiles = result.state.board.items.associateBy { it.id }
        assertEquals(2, tiles.getValue("t1").value)
        assertEquals(GridPosition(0, 0), tiles.getValue("t1").cells.single())
        assertEquals(4, tiles.getValue("t2").value)
        assertEquals(GridPosition(0, 1), tiles.getValue("t2").cells.single())
    }

    @Test
    fun `full board with a legal merge is accepted and spawns`() {
        val controller = controller(
            listOf(
                2, 2, 4, 4,
                8, 8, 16, 16,
                32, 32, 64, 64,
                128, 128, 2, 2,
            ),
        )
        val result = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertTrue(result.accepted)
        // Each row merges its two pairs; the spawn lands on one of the freed cells.
        val grid = mergeDropGrid(result.state.board)
        assertEquals(4, grid[0]); assertEquals(8, grid[1])
        assertEquals(16, grid[4]); assertEquals(32, grid[5])
        assertEquals(64, grid[8]); assertEquals(128, grid[9])
        assertEquals(256, grid[12]); assertEquals(4, grid[13])
        assertEquals(512L, result.state.score)
        assertEquals(9, result.state.board.items.size)
        val outputCells = setOf(0, 1, 4, 5, 8, 9, 12, 13).map { GridPosition(it / 4, it % 4) }.toSet()
        val spawned = result.state.board.items.single { it.id == "t25" }
        assertTrue(spawned.value == 2 || spawned.value == 4)
        assertTrue("spawn must take a freed cell", spawned.cells.single() !in outputCells)
        val slid = controller.lastChanges.single() as MergeDropChange.Slid
        assertEquals(8, slid.mergeOutputs.size)
        assertNotNull(slid.spawned)
    }

    @Test
    fun `maximum tier tiles never merge`() {
        val controller = controller(row(2048, 2048, 4, 4))
        val result = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertTrue(result.accepted)
        val grid = mergeDropGrid(result.state.board)
        assertEquals(2048, grid[0])
        assertEquals(2048, grid[1])
        assertEquals(8, grid[2])
        assertTrue(grid[3] == 0 || grid[3] == 2 || grid[3] == 4)
        assertEquals(8L, result.state.score)
        // The two maximum-tier tiles survive with their original ids.
        val survivors = result.state.board.items.filter { it.value == 2048 }.map { it.id }.toSet()
        assertEquals(setOf("t1", "t2"), survivors)
        assertEquals(4, result.state.board.items.size)
        assertNotNull(result.state.board.items.singleOrNull { it.id == "t6" })
    }

    @Test
    fun `merging into the maximum tier is allowed`() {
        val controller = controller(row(1024, 1024))
        val result = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertTrue(result.accepted)
        assertEquals(2048L, result.state.score)
        assertEquals(2048, mergeDropGrid(result.state.board)[0])
        val tiles = result.state.board.items
        assertEquals(2, tiles.size)
        assertEquals("t3", tiles.first { it.value == 2048 }.id)
        val spawned = tiles.single { it.id == "t4" }
        assertTrue(spawned.value == 2 || spawned.value == 4)
    }

    @Test
    fun `lost when no move or merge remains after the spawn`() {
        val controller = controller(
            listOf(
                8, 8, 4, 32,
                32, 16, 8, 16,
                2, 32, 2, 8,
                4, 2, 32, 2,
            ),
        )
        assertEquals(Outcome.RUNNING, controller.state.outcome)
        // Full board without vertical pairs: the upward slide is a no-op.
        val up = controller.dispatch(MergeDropAction.Slide(DropDirection.UP))
        assertFalse(up.accepted)
        assertEquals(MergeDropRejection.NO_EFFECT, up.rejectionCode)
        // The single horizontal pair merges; the spawn refills the only gap and
        // the resulting full board has no legal move or merge left.
        val result = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertTrue(result.accepted)
        assertEquals(Outcome.LOST, result.state.outcome)
        assertEquals(16, result.state.board.items.size)
        assertEquals(16L, result.state.score)
        // Terminal boundaries reject everything without mutation.
        val again = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertFalse(again.accepted)
        assertEquals(MergeDropRejection.GAME_FINISHED, again.rejectionCode)
        assertSame(result.state, again.state)
        val undo = controller.dispatch(MergeDropAction.Undo)
        assertFalse(undo.accepted)
        assertEquals(MergeDropRejection.GAME_FINISHED, undo.rejectionCode)
        assertSame(result.state, undo.state)
        val step = controller.step()
        assertSame(result.state, step.state)
        assertTrue(step.changes.isEmpty())
    }

    @Test
    fun `undo restores the previous board, score, rng and id counter exactly`() {
        val controller = controller(row(2))
        val before = controller.state
        val slid = controller.dispatch(MergeDropAction.Slide(DropDirection.RIGHT))
        assertTrue(slid.accepted)
        val undone = controller.dispatch(MergeDropAction.Undo)
        assertTrue(undone.accepted)
        assertEquals(before.board, undone.state.board)
        assertEquals(before.score, undone.state.score)
        assertEquals(before.rng, undone.state.rng)
        assertEquals(before.nextItemId, undone.state.nextItemId)
        assertNull(undone.state.undo)
        // Deterministic redo: with the rng restored, the same slide reproduces
        // the first slide's result exactly.
        val redone = controller.dispatch(MergeDropAction.Slide(DropDirection.RIGHT))
        assertEquals(slid.state, redone.state)
    }

    @Test
    fun `undo is rejected when there is nothing to undo`() {
        val controller = controller(row(2))
        val before = controller.state
        val result = controller.dispatch(MergeDropAction.Undo)
        assertFalse(result.accepted)
        assertEquals(MergeDropRejection.NOTHING_TO_UNDO, result.rejectionCode)
        assertSame(before, result.state)
        assertTrue(controller.dispatch(MergeDropAction.Slide(DropDirection.RIGHT)).accepted)
        assertTrue(controller.dispatch(MergeDropAction.Undo).accepted)
        val second = controller.dispatch(MergeDropAction.Undo)
        assertFalse(second.accepted)
        assertEquals(MergeDropRejection.NOTHING_TO_UNDO, second.rejectionCode)
    }

    @Test
    fun `undo depth is one - it returns to the immediately previous state`() {
        val controller = controller(
            listOf(
                2, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 4,
            ),
        )
        assertTrue(controller.dispatch(MergeDropAction.Slide(DropDirection.DOWN)).accepted)
        val afterFirst = controller.state
        assertTrue(controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT)).accepted)
        val undone = controller.dispatch(MergeDropAction.Undo)
        assertTrue(undone.accepted)
        assertEquals(afterFirst.board, undone.state.board)
        assertEquals(afterFirst.score, undone.state.score)
        assertEquals(afterFirst.rng, undone.state.rng)
        assertEquals(afterFirst.nextItemId, undone.state.nextItemId)
        assertNull(undone.state.undo)
    }

    @Test
    fun `terminal states are restored verbatim and reject everything`() {
        val deadBoard = listOf(
            2, 4, 2, 4,
            4, 2, 4, 2,
            2, 4, 2, 4,
            4, 2, 4, 2,
        )
        val lost = mergeDropState(deadBoard, score = 5, outcome = Outcome.LOST)
        val controller = MergeDropMode().create(mergeDropLevel(mergeDropState(deadBoard)), lost)
        assertSame(lost, controller.state)
        val slide = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertFalse(slide.accepted)
        assertEquals(MergeDropRejection.GAME_FINISHED, slide.rejectionCode)
        assertSame(lost, slide.state)
        val undo = controller.dispatch(MergeDropAction.Undo)
        assertFalse(undo.accepted)
        assertEquals(MergeDropRejection.GAME_FINISHED, undo.rejectionCode)
        assertSame(lost, undo.state)
        val step = controller.step()
        assertSame(lost, step.state)
        assertTrue(step.changes.isEmpty())
    }

    @Test
    fun `won outcome is also terminal when restored`() {
        val won = mergeDropState(row(0), outcome = Outcome.WON)
        val controller = MergeDropMode().create(mergeDropLevel(mergeDropState(row(0))), won)
        assertSame(won, controller.state)
        val slide = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertFalse(slide.accepted)
        assertEquals(MergeDropRejection.GAME_FINISHED, slide.rejectionCode)
        assertSame(won, slide.state)
    }

    @Test
    fun `restore preserves an in-progress game exactly, including undo availability`() {
        val start = mergeDropState(row(2))
        val controller = MergeDropMode().create(mergeDropLevel(start), null)
        val slid = controller.dispatch(MergeDropAction.Slide(DropDirection.RIGHT))
        assertTrue(slid.accepted)
        val mid = slid.state
        val restored = MergeDropMode().create(mergeDropLevel(start), mid)
        assertSame(mid, restored.state)
        val undone = restored.dispatch(MergeDropAction.Undo)
        assertTrue(undone.accepted)
        assertEquals(start.board, undone.state.board)
        assertEquals(start.rng, undone.state.rng)
    }

    @Test
    fun `identical restored states replay identically`() {
        val start = mergeDropState(
            listOf(
                2, 0, 0, 0,
                0, 0, 4, 0,
                0, 0, 0, 0,
                0, 2, 0, 0,
            ),
        )
        val seedController = MergeDropMode().create(mergeDropLevel(start), null)
        seedController.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        val restored = seedController.state
        val actions = listOf(
            MergeDropAction.Slide(DropDirection.UP),
            MergeDropAction.Slide(DropDirection.LEFT),
            MergeDropAction.Slide(DropDirection.DOWN),
            MergeDropAction.Slide(DropDirection.RIGHT),
        )
        val first = MergeDropMode().create(mergeDropLevel(start), restored)
        val second = MergeDropMode().create(mergeDropLevel(start), restored)
        assertSame(restored, first.state)
        var accepted = 0
        for (action in actions) {
            if (first.dispatch(action).accepted) accepted++
            second.dispatch(action)
        }
        assertTrue("replay should accept at least one action", accepted > 0)
        assertEquals(first.state, second.state)
    }

    @Test
    fun `step is a documented no-op for this fully discrete game`() {
        val controller = controller(row(2, 2))
        val before = controller.state
        val step = controller.step()
        assertEquals(emptyList<MergeDropChange>(), step.changes)
        assertSame(before, step.state)
    }

    @Test
    fun `rejected actions leave recorded changes untouched`() {
        val controller = controller(row(2))
        assertEquals(emptyList<MergeDropChange>(), controller.lastChanges)
        val rejected = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertFalse(rejected.accepted)
        assertEquals(emptyList<MergeDropChange>(), controller.lastChanges)
        assertTrue(controller.dispatch(MergeDropAction.Slide(DropDirection.RIGHT)).accepted)
        val slid = controller.lastChanges.single() as MergeDropChange.Slid
        assertEquals(DropDirection.RIGHT, slid.direction)
        assertEquals(0L, slid.scoreGained)
        assertNotNull(slid.spawned)
        assertTrue(controller.dispatch(MergeDropAction.Undo).accepted)
        val undone = controller.lastChanges.single() as MergeDropChange.Undone
        assertEquals(0L, undone.restoredScore)
    }

    @Test
    fun `score accumulates across accepted slides`() {
        val controller = controller(row(2, 2, 2, 2), score = 10)
        val result = controller.dispatch(MergeDropAction.Slide(DropDirection.LEFT))
        assertTrue(result.accepted)
        assertEquals(18L, result.state.score)
    }
}
