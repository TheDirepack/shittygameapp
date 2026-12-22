package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeDropReferenceModelTest {

    /** Reference 2048 line semantics: compact to the front, then merge each equal
     *  adjacent pair exactly once scanning front-to-back. */
    private fun referenceLine(line: List<Int>): Pair<List<Int>, Long> {
        val compacted = line.filter { it != 0 }
        val out = mutableListOf<Int>()
        var i = 0
        var gained = 0L
        while (i < compacted.size) {
            if (i + 1 < compacted.size && compacted[i] == compacted[i + 1] &&
                compacted[i] in 2 until 2048
            ) {
                out += compacted[i] * 2
                gained += (compacted[i] * 2).toLong()
                i += 2
            } else {
                out += compacted[i]
                i += 1
            }
        }
        while (out.size < line.size) out += 0
        return out to gained
    }

    /** Movement lines of the grid, each already ordered front-to-back. */
    private fun linesOf(direction: DropDirection, grid: List<Int>): List<List<Pair<GridPosition, Int>>> =
        when (direction) {
            DropDirection.LEFT -> (0 until 4).map { r ->
                (0 until 4).map { c -> GridPosition(r, c) to grid[r * 4 + c] }
            }
            DropDirection.RIGHT -> (0 until 4).map { r ->
                (3 downTo 0).map { c -> GridPosition(r, c) to grid[r * 4 + c] }
            }
            DropDirection.UP -> (0 until 4).map { c ->
                (0 until 4).map { r -> GridPosition(r, c) to grid[r * 4 + c] }
            }
            DropDirection.DOWN -> (0 until 4).map { c ->
                (3 downTo 0).map { r -> GridPosition(r, c) to grid[r * 4 + c] }
            }
        }

    /** Post-slide grid (before spawn) and score gain, per reference semantics. */
    private fun referenceSlide(
        grid: List<Int>,
        direction: DropDirection,
    ): Pair<List<Int>, Long> {
        val out = MutableList(16) { 0 }
        var gained = 0L
        for (line in linesOf(direction, grid)) {
            val (result, gain) = referenceLine(line.map { it.second })
            gained += gain
            line.withIndex().forEach { (position, entry) ->
                out[entry.first.row * 4 + entry.first.column] = result[position]
            }
        }
        return out to gained
    }

    @Test
    fun `the reference model follows 2048 line rules with a 2048 cap`() {
        val base = MutableList(16) { 0 }
        val g1 = base.toMutableList().also { it[0] = 2; it[1] = 2; it[2] = 2; it[3] = 2 }
        assertEquals(listOf(4, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
            referenceSlide(g1, DropDirection.LEFT).first)
        val g2 = base.toMutableList().also { it[0] = 4; it[1] = 4; it[2] = 4 }
        assertEquals(listOf(8, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
            referenceSlide(g2, DropDirection.LEFT).first)
        val g3 = base.toMutableList().also { it[0] = 2; it[4] = 2 }
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 0, 0, 0),
            referenceSlide(g3, DropDirection.DOWN).first)
        // 2048 never merges
        val g4 = base.toMutableList().also { it[0] = 2048; it[1] = 2048 }
        assertEquals(listOf(2048, 2048, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
            referenceSlide(g4, DropDirection.LEFT).first)
        assertEquals(0L, referenceSlide(g4, DropDirection.LEFT).second)
    }

    /** Random deterministic boards; compare the controller's post-slide grid (spawn
     *  removed) and score against the reference model. */
    @Test
    fun `random slides match the reference model`() {
        val rng = java.util.Random(20261211L)
        var checked = 0
        var rejected = 0
        repeat(5000) {
            val values = listOf(2, 4, 8, 16, 32, 64, 128, 256, 512, 1024, 2048)
            val grid = MutableList(16) { 0 }
            val density = 1 + rng.nextInt(16)
            val cells = (0 until 16).shuffled(rng).take(density)
            for (c in cells) grid[c] = values[rng.nextInt(values.size)]
            val direction = DropDirection.entries[rng.nextInt(4)]

            val controller = mergeDropController(grid)
            val before = controller.state
            val result = controller.dispatch(MergeDropAction.Slide(direction))
            val (referenceGrid, referenceGain) = referenceSlide(grid, direction)
            val changedUnderReference = referenceGrid != grid
            if (!result.accepted) {
                rejected++
                assertEquals("no-op mismatch: board=$grid dir=$direction",
                    false, changedUnderReference)
                return@repeat
            }
            checked++
            val spawned = (controller.lastChanges.single() as MergeDropChange.Slid).spawned
            val afterGrid = mergeDropGrid(result.state.board).toMutableList()
            if (spawned != null) {
                val cell = spawned.cells.single()
                assertEquals("spawn must take a cell the reference leaves empty: board=$grid dir=$direction",
                    0, referenceGrid[cell.row * 4 + cell.column])
                afterGrid[cell.row * 4 + cell.column] = 0
            }
            assertEquals("board=$grid dir=$direction", referenceGrid, afterGrid)
            assertEquals("board=$grid dir=$direction",
                before.score + referenceGain, result.state.score)
        }
        assertTrue("probe should check some boards", checked > 500)
    }

    @Test
    fun `generated play keeps ids cells and scores consistent`() {
        val rng = java.util.Random(7L)
        var slides = 0
        repeat(60) { runIndex ->
            val seed = 1000L + runIndex
            val level = MergeDropGenerator().generate(seed, runIndex % 4)
            val controller = MergeDropMode().create(level, null) as MergeDropController
            repeat(40) {
                val direction = DropDirection.entries[rng.nextInt(4)]
                val before = controller.state
                val result = controller.dispatch(MergeDropAction.Slide(direction))
                if (!result.accepted) {
                    val expected = if (before.outcome == Outcome.RUNNING) {
                        MergeDropRejection.NO_EFFECT
                    } else {
                        MergeDropRejection.GAME_FINISHED
                    }
                    assertEquals(expected, result.rejectionCode)
                    assertTrue(before === result.state)
                    return@repeat
                }
                slides++
                val after = result.state
                val ids = after.board.items.map { it.id }
                assertEquals(ids.size, ids.distinct().size)
                assertEquals(ids.size, after.board.items.flatMap { it.cells }.distinct().size)
                assertTrue(after.score >= before.score)
                assertTrue(after.nextItemId > before.nextItemId)
                // merge count == new-id count minus the spawn
                val oldIds = before.board.items.map { it.id }.toSet()
                val newIds = after.board.items.filter { it.id !in oldIds }
                val slid = controller.lastChanges.single() as MergeDropChange.Slid
                assertTrue("spawn present", slid.spawned != null || newIds.isEmpty())
                if (after.outcome == Outcome.LOST) {
                    assertTrue(controller.step().changes.isEmpty())
                    assertTrue(!controller.dispatch(MergeDropAction.Undo).accepted)
                }
            }
        }
        assertTrue(slides > 100)
    }

    @Test
    fun `redoing an undone slide reproduces it exactly`() {
        repeat(80) { runIndex ->
            val level = MergeDropGenerator().generate(500L + runIndex, runIndex % 3)
            val controller = MergeDropMode().create(level, null)
            var accepted = 0
            for (step in level.witness) {
                val action = (step as GameWitnessStep.Action).action
                val result = controller.dispatch(action)
                if (!result.accepted) break
                accepted++
                if (accepted % 2 == 1) continue
                assertTrue("undo must be available", controller.dispatch(MergeDropAction.Undo).accepted)
                val redone = controller.dispatch(action)
                assertTrue("redo must work", redone.accepted)
                assertEquals("redo must reproduce the slide for seed ${500L + runIndex}",
                    result.state, redone.state)
            }
        }
    }

    @Test
    fun `terminal boards reject every action without mutation`() {
        val dead = listOf(
            2, 4, 2, 4,
            4, 2, 4, 2,
            2, 4, 2, 4,
            4, 2, 4, 2,
        )
        for (outcome in listOf(Outcome.LOST, Outcome.WON)) {
            val state = mergeDropState(dead, outcome = outcome)
            val controller = MergeDropMode().create(mergeDropLevel(mergeDropState(dead)), state)
            for (action in listOf(
                MergeDropAction.Slide(DropDirection.LEFT),
                MergeDropAction.Slide(DropDirection.UP),
                MergeDropAction.Undo,
            )) {
                val before = controller.state
                val result = controller.dispatch(action)
                assertTrue(!result.accepted)
                assertEquals(MergeDropRejection.GAME_FINISHED, result.rejectionCode)
                assertTrue(before === result.state)
            }
        }
    }

    @Test
    fun `generated levels start running with the level scaled tile count`() {
        for (seed in 1..200L) {
            for (levelIndex in 0..3) {
                val level = MergeDropGenerator().generate(seed, levelIndex)
                assertEquals(Outcome.RUNNING, level.initialState.outcome)
                val tiles = MergeDropState.INITIAL_TILES + levelIndex / MergeDropGenerator.TILE_STEP
                assertEquals((1..tiles).map { "t$it" }, level.initialState.board.items.map { it.id }.sorted())
                assertTrue(level.witness.isNotEmpty())
                assertTrue(level.witness.size <= 12)
            }
        }
        // generator rejects negative level index via the level contract
        var threw = false
        try {
            MergeDropGenerator().generate(1L, -1)
        } catch (expected: IllegalArgumentException) {
            threw = true
        }
        assertTrue("negative levelIndex must be rejected", threw)
    }
}
