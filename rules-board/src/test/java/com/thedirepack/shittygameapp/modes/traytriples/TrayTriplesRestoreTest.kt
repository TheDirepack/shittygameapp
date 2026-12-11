package com.thedirepack.shittygameapp.modes.traytriples

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TrayTriplesRestoreTest {

    private val generator = TrayTriplesGenerator()
    private val mode = TrayTriplesMode()

    @Test
    fun `create without restored state starts from the level initial state`() {
        val level = generator.generate(21L, 0)
        val controller = mode.create(level)
        assertEquals(level.initialState, controller.state)
    }

    @Test
    fun `mid-game restore continues and wins through the real controller`() {
        val level = generator.generate(33L, 0)
        val controller = mode.create(level)
        val snapshotAt = 5
        var taps = 0
        for (step in level.witness) {
            if (taps >= snapshotAt) break
            if (step is GameWitnessStep.Action) {
                assertTrue(controller.dispatch(step.action).accepted)
                taps++
            }
        }
        val midGame = controller.state

        val restored = mode.create(level, midGame)
        assertEquals(midGame, restored.state)

        var index = 0
        for (step in level.witness) {
            if (step !is GameWitnessStep.Action) continue
            index++
            if (index <= snapshotAt) continue
            val result = restored.dispatch(step.action)
            assertTrue("restore replay rejected at tap $index: ${result.rejectionCode}", result.accepted)
        }
        assertEquals(Outcome.WON, restored.state.outcome)
    }

    @Test
    fun `restore preserves a terminal outcome instead of recomputing it`() {
        val level = generator.generate(9L, 0)
        val lost = level.initialState.copy(outcome = Outcome.LOST)
        val controller = mode.create(level, lost)
        assertEquals(Outcome.LOST, controller.state.outcome)
        // A terminal restored state rejects gameplay even though the board is full.
        val firstTap = (level.witness.first() as GameWitnessStep.Action).action
        val result = controller.dispatch(firstTap)
        assertTrue(!result.accepted)
        assertEquals(TrayTriplesRejection.GAME_FINISHED.name, result.rejectionCode)
        assertEquals(Outcome.LOST, controller.state.outcome)

        val won = level.initialState.copy(outcome = Outcome.WON)
        val winRestored = mode.create(level, won)
        assertEquals(Outcome.WON, winRestored.state.outcome)
    }

    @Test
    fun `restore accepts a tray that holds tapped items mid-game`() {
        val level = generator.generate(17L, 0)
        val controller = mode.create(level)
        // Tap a single item so the tray is non-empty, then restore mid-game.
        val firstTap = (level.witness.first() as GameWitnessStep.Action).action
        assertTrue(controller.dispatch(firstTap).accepted)
        val midGame = controller.state
        assertTrue(midGame.tray.isNotEmpty())

        val restored = mode.create(level, midGame)
        assertEquals(midGame, restored.state)
        assertEquals(midGame.tray, restored.state.tray)
    }

    @Test
    fun `restore accepts a state with legitimately cleared items absent`() {
        val level = generator.generate(4L, 0)
        val cleared = level.initialState.copy(boardItems = level.initialState.boardItems.drop(1))
        val restored = mode.create(level, cleared)
        assertEquals(cleared, restored.state)
    }

    @Test
    fun `restore rejects a state with a foreign item`() {
        val level = generator.generate(4L, 0)
        val foreign = TrayTriplesItem("foreign-item", 99, 0, 0, 0)
        val broken = level.initialState.copy(
            boardItems = level.initialState.boardItems + foreign,
        )
        assertThrows(IllegalArgumentException::class.java) { mode.create(level, broken) }
    }

    @Test
    fun `restore rejects a tampered item definition`() {
        val level = generator.generate(4L, 0)
        val tampered = level.initialState.boardItems.toMutableList()
        val victim = tampered[0]
        tampered[0] = victim.copy(category = victim.category + 100)
        val broken = level.initialState.copy(boardItems = tampered)
        assertThrows(IllegalArgumentException::class.java) { mode.create(level, broken) }
    }

    @Test
    fun `restore rejects an item moved between board and tray inconsistently`() {
        val level = generator.generate(4L, 0)
        // Duplicate the first board item into the tray; the original stays on the board.
        val duplicated = level.initialState.boardItems.first()
        val broken = try {
            level.initialState.copy(tray = listOf(duplicated))
        } catch (e: IllegalArgumentException) {
            return // state invariants reject it before validation — also acceptable
        }
        assertThrows(IllegalArgumentException::class.java) { mode.create(level, broken) }
    }

    @Test
    fun `restore rejects the wrong item at the same cell and layer`() {
        val level = generator.generate(4L, 0)
        val victim = level.initialState.boardItems.first()
        // Swap in a different item id at the same coordinates.
        val impostor = victim.copy(id = "impostor")
        val board = level.initialState.boardItems.map { if (it.id == victim.id) impostor else it }
        val broken = level.initialState.copy(boardItems = board)
        assertThrows(IllegalArgumentException::class.java) { mode.create(level, broken) }
    }
}
