package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeBoardControllerTest {

    private fun place(offerId: String, rotation: Int = 0, row: Int, column: Int) =
        ShapeBoardAction.Place(offerId, rotation, row, column)

    @Test
    fun `accepted placement occupies the complete transformed footprint atomically`() {
        val game = controllerFor(
            testState(ShapeBoardGrid.empty(5), hand("h0" to ShapeId.DUO, "h1" to ShapeId.SINGLE)),
        )
        val before = game.state

        val result = game.dispatch(place("h0", rotation = 1, row = 2, column = 3))

        assertTrue(result.accepted)
        assertEquals(null, result.rejectionCode)
        val after = result.state
        assertEquals(cells(2 to 3, 3 to 3), after.grid.occupied)
        assertEquals(listOf("h1"), after.offers.map { it.id })
        assertEquals(1, after.placements)
        assertEquals(2L, after.score)
        assertEquals(0, after.linesCleared)
        assertEquals(0, after.nextBagIndex)
        assertEquals(Outcome.RUNNING, after.outcome)
        assertFalse(before === after)
        assertSame(after, game.state)
    }

    @Test
    fun `unknown offer id is rejected without mutation`() {
        val game = controllerFor(
            testState(ShapeBoardGrid.empty(5), hand("h0" to ShapeId.SINGLE)),
        )
        val before = game.state

        val result = game.dispatch(place("nope", row = 0, column = 0))

        assertFalse(result.accepted)
        assertEquals(ShapeBoardRejections.UNKNOWN_OFFER, result.rejectionCode)
        assertSame(before, result.state)
        assertSame(before, game.state)
    }

    @Test
    fun `rotations outside zero to three are rejected without mutation`() {
        val game = controllerFor(
            testState(ShapeBoardGrid.empty(5), hand("h0" to ShapeId.SINGLE)),
        )
        val before = game.state

        for (rotation in listOf(4, -1, 7)) {
            val result = game.dispatch(place("h0", rotation = rotation, row = 0, column = 0))
            assertFalse(result.accepted)
            assertEquals(ShapeBoardRejections.INVALID_ROTATION, result.rejectionCode)
            assertSame(before, result.state)
        }
        assertSame(before, game.state)
    }

    @Test
    fun `anchors outside the grid are rejected without mutation`() {
        val game = controllerFor(
            testState(ShapeBoardGrid.empty(5), hand("h0" to ShapeId.DUO)),
        )
        val before = game.state

        for (anchor in listOf(5 to 0, -1 to 0, 0 to -1, 0 to 5, 4 to 4)) {
            val result = game.dispatch(place("h0", row = anchor.first, column = anchor.second))
            assertFalse("anchor $anchor", result.accepted)
            assertEquals("anchor $anchor", ShapeBoardRejections.OUT_OF_BOUNDS, result.rejectionCode)
            assertSame(before, result.state)
        }
        // A horizontal DUO anchored at (0,4) would need column 5.
        val edge = game.dispatch(place("h0", row = 0, column = 4))
        assertFalse(edge.accepted)
        assertEquals(ShapeBoardRejections.OUT_OF_BOUNDS, edge.rejectionCode)
        assertSame(before, game.state)
    }

    @Test
    fun `placements overlapping occupied cells are rejected without mutation`() {
        val game = controllerFor(
            testState(ShapeBoardGrid(5, cells(2 to 2)), hand("h0" to ShapeId.DUO)),
        )
        val before = game.state

        val direct = game.dispatch(place("h0", row = 2, column = 2))
        assertFalse(direct.accepted)
        assertEquals(ShapeBoardRejections.CELL_OCCUPIED, direct.rejectionCode)
        assertSame(before, direct.state)

        val partial = game.dispatch(place("h0", row = 2, column = 1))
        assertFalse(partial.accepted)
        assertEquals(ShapeBoardRejections.CELL_OCCUPIED, partial.rejectionCode)
        assertSame(before, partial.state)
        assertSame(before, game.state)
    }

    @Test
    fun `terminal states reject every gameplay action with GAME_FINISHED before other checks`() {
        val game = controllerFor(
            testState(
                ShapeBoardGrid(5, cells(1 to 1, 1 to 4, 4 to 1, 4 to 4)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.SQUARE3),
            ),
        )
        game.dispatch(place("h0", row = 0, column = 0))
        assertEquals(Outcome.LOST, game.state.outcome)
        val terminal = game.state

        val result = game.dispatch(place("nonsense", rotation = 42, row = -5, column = -5))

        assertFalse(result.accepted)
        assertEquals(ShapeBoardRejections.GAME_FINISHED, result.rejectionCode)
        assertSame(terminal, result.state)
        assertSame(terminal, game.state)
    }

    @Test
    fun `step is a documented no-op in running and terminal states`() {
        val game = controllerFor(
            testState(ShapeBoardGrid.empty(5), hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO)),
        )
        val running = game.state

        val stepped = game.step()
        assertSame(running, stepped.state)
        assertEquals(emptyList<ShapeBoardChange>(), stepped.changes)
        assertSame(running, game.state)

        // Drive to a deterministic terminal state: the SQUARE3 fits nowhere on this board.
        val stuck = controllerFor(
            testState(
                ShapeBoardGrid(5, cells(1 to 1, 1 to 4, 4 to 1, 4 to 4)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.SQUARE3),
            ),
        )
        stuck.dispatch(place("h0", row = 0, column = 0))
        assertEquals(Outcome.LOST, stuck.state.outcome)
        val terminal = stuck.state

        val terminalStep = stuck.step()
        assertSame(terminal, terminalStep.state)
        assertEquals(emptyList<ShapeBoardChange>(), terminalStep.changes)
        assertSame(terminal, stuck.state)
    }

    @Test
    fun `completing one row clears it and scores the line`() {
        val game = controllerFor(
            testState(
                ShapeBoardGrid(5, cells(0 to 0, 0 to 1, 0 to 2, 0 to 3)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO),
            ),
        )

        val result = game.dispatch(place("h0", row = 0, column = 4))

        assertTrue(result.accepted)
        val after = result.state
        assertEquals("row 0 is cleared", emptySet<GridPosition>(), after.grid.occupied)
        assertEquals(1, after.linesCleared)
        assertEquals(ShapeBoardScoring.placementScore(1) + ShapeBoardScoring.clearScore(1), after.score)
        assertEquals(1L + ShapeBoardScoring.LINE_SCORE, after.score)
        assertEquals(listOf("h1"), after.offers.map { it.id })
        assertEquals(0, after.nextBagIndex)
        assertEquals(Outcome.RUNNING, after.outcome)
    }

    @Test
    fun `row and column complete simultaneously and the shared cell is counted once`() {
        val before = testState(
            ShapeBoardGrid(5, cells(2 to 0, 2 to 1, 2 to 2, 2 to 4, 0 to 3, 1 to 3, 3 to 3, 4 to 3)),
            hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO),
        )
        val game = controllerFor(before)

        val result = game.dispatch(place("h0", row = 2, column = 3))

        assertTrue(result.accepted)
        val after = result.state
        assertEquals("both lines met at (2,3) and removed everything", emptySet<GridPosition>(), after.grid.occupied)
        assertEquals(2, after.linesCleared)
        assertEquals(1L + 2 * ShapeBoardScoring.LINE_SCORE + ShapeBoardScoring.MULTI_LINE_BONUS, after.score)

        val placed = before.grid.occupied + cells(2 to 3)
        val cleared = placed - after.grid.occupied
        assertEquals("row (5) + column (5) - one shared cell", 9, cleared.size)
        assertTrue(cleared.contains(GridPosition(2, 3)))
    }

    @Test
    fun `line clears accumulate across separate placements`() {
        val game = controllerFor(
            testState(
                ShapeBoardGrid(5, cells(0 to 0, 0 to 1, 0 to 2, 0 to 3, 1 to 1, 1 to 2, 1 to 3, 1 to 4)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.SINGLE, "h2" to ShapeId.DUO),
            ),
        )

        assertTrue(game.dispatch(place("h0", row = 0, column = 4)).accepted)
        val mid = game.state
        assertEquals("row 0 cleared, row 1 untouched", cells(1 to 1, 1 to 2, 1 to 3, 1 to 4), mid.grid.occupied)
        assertEquals(1, mid.linesCleared)

        assertTrue(game.dispatch(place("h1", row = 1, column = 0)).accepted)
        val after = game.state
        assertEquals(emptySet<GridPosition>(), after.grid.occupied)
        assertEquals(2, after.linesCleared)
        assertEquals(2L * (1L + ShapeBoardScoring.LINE_SCORE), after.score)
        assertEquals(listOf("h2"), after.offers.map { it.id })
    }

    @Test
    fun `an emptied hand refills deterministically from the bag`() {
        val seed = 7L
        val levelIndex = 0
        val game = controllerFor(
            testState(ShapeBoardGrid.empty(5), hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO)),
            seed = seed,
            levelIndex = levelIndex,
        )

        assertTrue(game.dispatch(place("h0", row = 0, column = 0)).accepted)
        val beforeRefill = game.state
        assertEquals(0, beforeRefill.nextBagIndex)

        assertTrue(game.dispatch(place("h1", row = 2, column = 2)).accepted)
        val after = game.state

        val bagSeed = ShapeBag.bagSeedFor(seed, levelIndex)
        val expected = ShapeBag.refill(bagSeed, firstIndex = 0)
        assertEquals(expected.offers, after.offers)
        assertEquals(ShapeBag.HAND_SIZE, after.nextBagIndex)
        assertEquals(3L, after.score)
        assertEquals(
            ShapeBoardOutcome.evaluate(ShapeBoardTarget.Endless, 0, after.grid, after.offers),
            after.outcome,
        )

        val replay = controllerFor(
            testState(ShapeBoardGrid.empty(5), hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO)),
            seed = seed,
            levelIndex = levelIndex,
        )
        replay.dispatch(place("h0", row = 0, column = 0))
        replay.dispatch(place("h1", row = 2, column = 2))
        assertEquals(after, replay.state)
    }

    @Test
    fun `endless game is lost exactly when no offered shape fits`() {
        // These four cells hit every 3x3 window of a 5x5 grid, so the SQUARE3 fits nowhere.
        val game = controllerFor(
            testState(
                ShapeBoardGrid(5, cells(1 to 1, 1 to 4, 4 to 1, 4 to 4)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.SQUARE3),
            ),
        )
        assertEquals(Outcome.RUNNING, game.state.outcome)

        val result = game.dispatch(place("h0", row = 0, column = 0))

        assertTrue("the placement itself is legal", result.accepted)
        assertEquals(Outcome.LOST, result.state.outcome)
        assertEquals(cells(0 to 0, 1 to 1, 1 to 4, 4 to 1, 4 to 4), result.state.grid.occupied)
        assertEquals(listOf("h1"), result.state.offers.map { it.id })
    }

    @Test
    fun `endless game keeps running while at least one offer fits`() {
        val game = controllerFor(
            testState(
                ShapeBoardGrid(5, cells(1 to 1, 1 to 4, 4 to 1, 4 to 4)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.SINGLE),
            ),
        )

        val result = game.dispatch(place("h0", row = 0, column = 0))

        assertTrue(result.accepted)
        assertEquals(Outcome.RUNNING, result.state.outcome)
    }

    @Test
    fun `finite target wins exactly when the threshold is reached`() {
        val game = controllerFor(
            testState(
                ShapeBoardGrid(5, cells(0 to 0, 0 to 1, 0 to 2, 0 to 3)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO),
                target = ShapeBoardTarget.Lines(toWin = 1),
            ),
        )

        val result = game.dispatch(place("h0", row = 0, column = 4))

        assertTrue(result.accepted)
        assertEquals(Outcome.WON, result.state.outcome)
        assertEquals(1, result.state.linesCleared)

        val terminal = game.state
        val further = game.dispatch(place("h1", row = 4, column = 4))
        assertFalse(further.accepted)
        assertEquals(ShapeBoardRejections.GAME_FINISHED, further.rejectionCode)
        assertSame(terminal, further.state)
    }

    @Test
    fun `finite target below the threshold loses when no offer fits`() {
        val seed = seedWithoutBarRefills()
        val game = controllerFor(
            testState(
                ShapeBoardGrid(5, cells(1 to 1, 1 to 4, 4 to 1, 4 to 4)),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.SQUARE3),
                target = ShapeBoardTarget.Lines(toWin = 2),
            ),
            seed = seed,
        )

        val result = game.dispatch(place("h0", row = 0, column = 4))

        assertTrue(result.accepted)
        assertEquals("no lines cleared is below the target", 0, result.state.linesCleared)
        assertEquals(Outcome.LOST, result.state.outcome)
    }

    @Test
    fun `win takes precedence over a simultaneous no-fit loss`() {
        val seed = seedWithoutBarRefills()
        val game = controllerFor(
            testState(
                ShapeBoardGrid(
                    5,
                    cells(0 to 0, 0 to 1, 0 to 2, 0 to 3) +
                        cells(
                            1 to 0, 1 to 1, 1 to 2, 1 to 3, 1 to 4,
                            2 to 0, 2 to 1, 2 to 2, 2 to 3, 2 to 4,
                            3 to 0, 3 to 1, 3 to 2, 3 to 3, 3 to 4,
                            4 to 0, 4 to 1, 4 to 2, 4 to 3, 4 to 4,
                        ),
                ),
                hand("h0" to ShapeId.SINGLE),
                target = ShapeBoardTarget.Lines(toWin = 1),
            ),
            seed = seed,
        )

        val result = game.dispatch(place("h0", row = 0, column = 4))

        assertTrue(result.accepted)
        // The refill holds no bar, so nothing fits the cleared row-0 strip: the loss
        // condition is simultaneously true, but the reached target wins.
        assertEquals(Outcome.WON, result.state.outcome)
    }

    @Test
    fun `placing a later offer keeps the remaining hand order stable`() {
        val game = controllerFor(
            testState(
                ShapeBoardGrid.empty(5),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.DUO, "h2" to ShapeId.TRIO),
            ),
        )

        val result = game.dispatch(place("h1", row = 3, column = 3))

        assertTrue(result.accepted)
        assertEquals(listOf("h0", "h2"), result.state.offers.map { it.id })
    }

    @Test
    fun `score accumulates across placements without clears`() {
        val game = controllerFor(
            testState(
                ShapeBoardGrid.empty(5),
                hand("h0" to ShapeId.SINGLE, "h1" to ShapeId.TRIO),
            ),
        )

        game.dispatch(place("h0", row = 0, column = 0))
        val after = game.state
        assertEquals(1L, after.score)

        game.dispatch(place("h1", row = 3, column = 0))
        assertEquals(4L, game.state.score)
        assertEquals(2, game.state.placements)
    }

    /** Finds a deterministic seed whose first three refill draws contain no single-row bar. */
    private fun seedWithoutBarRefills(): Long {
        val bars = setOf(ShapeId.SINGLE, ShapeId.DUO, ShapeId.TRIO, ShapeId.QUAD, ShapeId.QUINT)
        for (seed in 0L until 1_000L) {
            val bagSeed = ShapeBag.bagSeedFor(seed, 0)
            val draws = (0 until ShapeBag.HAND_SIZE).map { ShapeBag.shapeAt(bagSeed, it) }
            if (draws.none { it in bars }) return seed
        }
        error("no suitable seed found within the bounded search")
    }
}
