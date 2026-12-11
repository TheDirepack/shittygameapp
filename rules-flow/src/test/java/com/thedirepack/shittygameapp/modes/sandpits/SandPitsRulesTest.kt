package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SandPitsRulesTest {

    private fun mode(): SandPitsMode = SandPitsMode()

    @Test
    fun `grain falls exactly one cell down per step`() {
        val state = testState(
            rows = listOf("1.", "..", ".."),
            receivers = listOf(receiver("a", 1, 0, capacity = 1)),
        )
        val game = mode().create(testLevel(state))

        val after = game.step().state

        assertEquals(listOf(GridPosition(1, 0)), after.grains())
        assertEquals(1, after.fieldGrains)
        assertTrue(after.conservation().balanced)
    }

    @Test
    fun `blocked grain prefers down-left over down-right`() {
        // Grain blocked below; both diagonals are open.
        val state = testState(
            rows = listOf(
                ".1.",
                ".#.",
            ),
            receivers = listOf(receiver("a", 1, 0, capacity = 1)),
        )
        val game = mode().create(testLevel(state))

        val after = game.step().state

        assertEquals(listOf(GridPosition(1, 0)), after.grains())
    }

    @Test
    fun `blocked grain uses down-right when down-left is blocked`() {
        val state = testState(
            rows = listOf(
                ".1.",
                "##.", // down blocked by wall, down-left out of bounds/wall, down-right open
            ),
            receivers = listOf(receiver("a", 1, 2, capacity = 1)),
        )
        val game = mode().create(testLevel(state))

        val after = game.step().state

        // Down-left is column 0 which is a wall; down-right (2) is open.
        assertEquals(listOf(GridPosition(1, 2)), after.grains())
    }

    @Test
    fun `grain stays when down and both diagonals are blocked`() {
        val state = testState(
            rows = listOf(
                ".1.",
                "###",
            ),
        )
        val game = mode().create(testLevel(state))

        val result = game.step()

        assertTrue(result.changes.isEmpty())
        assertEquals(listOf(GridPosition(0, 1)), result.state.grains())
    }

    @Test
    fun `bottom row grain exits into a compatible receiver and fills it atomically`() {
        val state = testState(
            rows = listOf("1"),
            receivers = listOf(receiver("a", 1, 0, capacity = 1)),
        )
        val game = mode().create(testLevel(state))

        val result = game.step()

        assertEquals(Outcome.WON, result.state.outcome)
        assertEquals(1, result.state.receivers.single().filled)
        assertEquals(1, result.state.grainsReceived)
        assertEquals(0, result.state.fieldGrains)
        assertEquals(listOf(SandPitsChange.GrainReceived("a", 1, 0)), result.changes)
        assertTrue(result.state.conservation().balanced)
    }

    @Test
    fun `wrong color never enters a receiver and is a declared loss`() {
        val state = testState(
            rows = listOf("2"),
            receivers = listOf(receiver("a", 1, 0, capacity = 2)),
        )
        val game = mode().create(testLevel(state))

        val result = game.step()

        assertEquals(0, result.state.receivers.single().filled)
        assertEquals(1, result.state.grainsLost)
        assertEquals(listOf(SandPitsChange.GrainLost(2, 0)), result.changes)
        assertTrue(result.state.conservation().balanced)
    }

    @Test
    fun `full receiver turns would-be collection into a declared loss`() {
        val state = testState(
            rows = listOf("1"),
            receivers = listOf(receiver("a", 1, 0, capacity = 1, filled = 1)),
            grainsReceived = 1,
        )
        val game = mode().create(testLevel(state))

        val result = game.step()

        assertEquals(1, result.state.receivers.single().filled)
        assertEquals(1, result.state.grainsLost)
    }

    @Test
    fun `grain exiting outside every mouth is a declared loss`() {
        val state = testState(
            rows = listOf("..1"),
            receivers = listOf(receiver("a", 1, 0, capacity = 1)),
        )
        val game = mode().create(testLevel(state))

        val result = game.step()

        assertEquals(1, result.state.grainsLost)
        assertEquals(0, result.state.grainsReceived)
    }

    @Test
    fun `stacked grains fall bottom-up within one step`() {
        // Bottom grain exits; the grain above drops into its vacated cell in the same step.
        val state = testState(
            rows = listOf(
                "1",
                "1",
            ),
            receivers = listOf(receiver("a", 1, 0, capacity = 2)),
        )
        val game = mode().create(testLevel(state))

        val first = game.step()

        assertEquals(listOf(GridPosition(1, 0)), first.state.grains())
        assertEquals(1, first.state.grainsReceived)
        assertTrue(first.changes.filterIsInstance<SandPitsChange.GrainMoved>().isNotEmpty())

        val second = game.step()
        assertEquals(0, second.state.fieldGrains)
        assertEquals(Outcome.WON, second.state.outcome)
    }

    @Test
    fun `capacity overflow across steps yields received then declared loss`() {
        val state = testState(
            rows = listOf(
                "1.",
                "1.",
            ),
            receivers = listOf(
                receiver("a", 1, 0, capacity = 1),
                receiver("b", 2, 1, capacity = 1),
            ),
        )
        val game = mode().create(testLevel(state))

        game.step() // bottom grain collected (1/1 full), upper grain drops a row
        val second = game.step() // upper grain exits against a full receiver

        assertEquals(1, second.state.grainsReceived)
        assertEquals(1, second.state.grainsLost)
        assertTrue(second.state.conservation().balanced)
    }

    @Test
    fun `receiver with mismatched color never collects even when mouth is under the grain`() {
        val state = testState(
            rows = listOf("3"),
            receivers = listOf(receiver("a", 2, 0, capacity = 3)),
        )
        val game = mode().create(testLevel(state))

        val result = game.step()

        assertEquals(0, result.state.receivers.single().filled)
        assertEquals(1, result.state.grainsLost)
        assertEquals(Outcome.LOST, result.state.outcome) // received(0) + field(0) < capacity(3)
    }

    @Test
    fun `wall completely encloses a grain and keeps it in the field`() {
        val state = testState(
            rows = listOf(
                "###",
                "#1#",
                "###",
            ),
        )
        val game = mode().create(testLevel(state))

        val result = game.step()

        assertTrue(result.changes.isEmpty())
        assertEquals(listOf(GridPosition(1, 1)), result.state.grains())
        assertEquals(Outcome.RUNNING, result.state.outcome)
    }

    @Test
    fun `loss is declared as soon as completion becomes impossible even with grains in field`() {
        // Bottom grain is the wrong color for the only receiver; capacity 2 cannot be met anymore.
        val state = testState(
            rows = listOf(
                "1",
                "2",
            ),
            receivers = listOf(receiver("a", 1, 0, capacity = 2)),
        )
        val game = mode().create(testLevel(state))

        val first = game.step()

        assertEquals(Outcome.LOST, first.state.outcome)
        assertEquals(1, first.state.grainsLost)
        assertEquals(1, first.state.fieldGrains) // the color-1 grain is still in the field
    }

    @Test
    fun `grains stack and settle fully draining to a loss when pits never fill`() {
        val state = testState(
            rows = listOf(
                "2",
                "2",
            ),
            receivers = listOf(receiver("a", 1, 0, capacity = 2)),
        )
        val game = mode().create(testLevel(state))

        var guard = 0
        while (game.state.outcome == Outcome.RUNNING && guard++ < 100) {
            game.step()
        }

        assertEquals(Outcome.LOST, game.state.outcome)
        assertEquals(1, game.state.grainsLost)
        assertEquals(1, game.state.fieldGrains)
    }
}
