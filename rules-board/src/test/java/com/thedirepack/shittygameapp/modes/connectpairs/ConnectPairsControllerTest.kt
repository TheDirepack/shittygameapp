package com.thedirepack.shittygameapp.modes.connectpairs

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectPairsControllerTest {

    // Canonical 3x3 board (row-major indices):
    //  0 1 2
    //  3 4 5
    //  6 7 8
    // Pair 0 owns endpoints 0 and 2 (top corners); pair 1 owns 6 and 8 (bottom corners).

    private fun state(
        blocked: Set<Int> = emptySet(),
        endpoints: Map<Int, Int> = mapOf(0 to 0, 2 to 0, 6 to 1, 8 to 1),
        // Cell 3 is a dead-end notch that no 6..8 path can cover, so the board requires
        // exactly the cells its two solution paths can cover.
        required: Set<Int> = setOf(0, 1, 2, 4, 5, 6, 7, 8),
        paths: Map<Int, List<Int>> = emptyMap(),
        activePair: Int? = null,
        movesMade: Int = 0,
        outcome: Outcome = Outcome.RUNNING,
        width: Int = 3,
        height: Int = 3,
    ) = ConnectPairsState(
        width = width,
        height = height,
        blockedCells = blocked,
        endpoints = endpoints,
        requiredCells = required,
        paths = paths,
        activePair = activePair,
        movesMade = movesMade,
        outcome = outcome,
    )

    private fun level(
        initial: ConnectPairsState,
        witness: List<GameWitnessStep<ConnectPairsAction>> = emptyList(),
    ): GameLevel<ConnectPairsState, ConnectPairsAction> =
        GameLevel(
            gameId = "connect_pairs",
            rulesVersion = 1,
            generatorId = "connect_pairs",
            generatorVersion = 1,
            seed = 42L,
            levelIndex = 0,
            initialState = initial,
            witness = witness,
        )

    private fun controller(
        initial: ConnectPairsState = state(),
    ): GameController<ConnectPairsState, ConnectPairsAction, ConnectPairsChange> =
        ConnectPairsMode().create(level(initial))

    private fun dispatchAll(
        controller: GameController<ConnectPairsState, ConnectPairsAction, ConnectPairsChange>,
        actions: List<ConnectPairsAction>,
    ) {
        for (action in actions) {
            val result = controller.dispatch(action)
            assertTrue("action must be accepted: $action", result.accepted)
        }
    }

    private fun assertRejected(
        controller: GameController<ConnectPairsState, ConnectPairsAction, ConnectPairsChange>,
        action: ConnectPairsAction,
        code: String,
    ) {
        val before = controller.state
        val result = controller.dispatch(action)
        assertEquals("action must be rejected: $action", false, result.accepted)
        assertEquals(code, result.rejectionCode)
        assertSame("rejected action must not mutate state: $action", before, result.state)
    }

    /** Top row for pair 0, then the long route for pair 1 through cells 7,4,5. */
    private fun fullSolution(): List<ConnectPairsAction> = listOf(
        ConnectPairsAction.Draw(0, 0),
        ConnectPairsAction.Draw(0, 1),
        ConnectPairsAction.Draw(0, 2),
        ConnectPairsAction.Draw(1, 6),
        ConnectPairsAction.Draw(1, 7),
        ConnectPairsAction.Draw(1, 4),
        ConnectPairsAction.Draw(1, 5),
        ConnectPairsAction.Draw(1, 8),
    )

    @Test
    fun `starting a path on an endpoint creates an active in-progress path`() {
        val controller = controller()
        val result = controller.dispatch(ConnectPairsAction.Draw(0, 0))
        assertTrue(result.accepted)
        assertEquals(listOf(0), result.state.paths[0])
        assertEquals(0, result.state.activePair)
        assertEquals(1, result.state.movesMade)
        assertEquals(Outcome.RUNNING, result.state.outcome)
    }

    @Test
    fun `starting off a pair endpoint is rejected without mutation`() {
        val controller = controller()
        assertRejected(controller, ConnectPairsAction.Draw(0, 1), ConnectPairsRejection.NOT_AN_ENDPOINT)
        assertRejected(controller, ConnectPairsAction.Draw(0, 4), ConnectPairsRejection.NOT_AN_ENDPOINT)
    }

    @Test
    fun `starting on another pair's endpoint is rejected`() {
        val controller = controller()
        assertRejected(controller, ConnectPairsAction.Draw(0, 6), ConnectPairsRejection.NOT_AN_ENDPOINT)
        assertRejected(controller, ConnectPairsAction.Draw(1, 0), ConnectPairsRejection.NOT_AN_ENDPOINT)
    }

    @Test
    fun `unknown pair ids are rejected for draw and erase`() {
        val controller = controller()
        assertRejected(controller, ConnectPairsAction.Draw(2, 0), ConnectPairsRejection.INVALID_PAIR)
        assertRejected(controller, ConnectPairsAction.Draw(-1, 0), ConnectPairsRejection.INVALID_PAIR)
        assertRejected(controller, ConnectPairsAction.Erase(2), ConnectPairsRejection.INVALID_PAIR)
        assertRejected(controller, ConnectPairsAction.Erase(-1), ConnectPairsRejection.INVALID_PAIR)
    }

    @Test
    fun `out of bounds cells are rejected without mutation`() {
        val controller = controller()
        assertRejected(controller, ConnectPairsAction.Draw(0, 9), ConnectPairsRejection.OUT_OF_BOUNDS)
        assertRejected(controller, ConnectPairsAction.Draw(0, -1), ConnectPairsRejection.OUT_OF_BOUNDS)
    }

    @Test
    fun `extensions must be orthogonally adjacent to the head`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0)))
        val afterStart = controller.state
        // Straight-line jumps and diagonals are all broken paths.
        assertRejected(controller, ConnectPairsAction.Draw(0, 8), ConnectPairsRejection.NOT_ADJACENT)
        assertRejected(controller, ConnectPairsAction.Draw(0, 4), ConnectPairsRejection.NOT_ADJACENT)
        assertSame(afterStart, controller.state)
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 1)))
        assertRejected(controller, ConnectPairsAction.Draw(0, 3), ConnectPairsRejection.NOT_ADJACENT)
        assertRejected(controller, ConnectPairsAction.Draw(0, 5), ConnectPairsRejection.NOT_ADJACENT)
        // Stepping onto the current head is not a step at all.
        assertRejected(controller, ConnectPairsAction.Draw(0, 1), ConnectPairsRejection.NOT_ADJACENT)
    }

    @Test
    fun `extensions cannot enter blocked cells`() {
        val required = setOf(0, 2, 4, 5, 6, 7, 8)
        val controller = controller(state(blocked = setOf(1), required = required))
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0)))
        assertRejected(controller, ConnectPairsAction.Draw(0, 1), ConnectPairsRejection.BLOCKED_CELL)
    }

    @Test
    fun `extensions cannot re-enter their own path`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1)))
        assertRejected(controller, ConnectPairsAction.Draw(0, 0), ConnectPairsRejection.CELL_OCCUPIED)
    }

    @Test
    fun `extensions cannot cross another color's path`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1)))
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(1, 6), ConnectPairsAction.Draw(1, 3), ConnectPairsAction.Draw(1, 4)))
        assertEquals(listOf(0, 1), controller.state.paths[0])
        assertEquals(listOf(6, 3, 4), controller.state.paths[1])
        // Cell 1 is covered by pair 0; pair 1 may not cross it.
        assertRejected(controller, ConnectPairsAction.Draw(1, 1), ConnectPairsRejection.CELL_OCCUPIED)
    }

    @Test
    fun `extensions cannot enter another pair's reserved endpoint`() {
        val controller = controller()
        dispatchAll(
            controller,
            listOf(
                ConnectPairsAction.Draw(1, 6),
                ConnectPairsAction.Draw(1, 3),
                ConnectPairsAction.Draw(1, 4),
                ConnectPairsAction.Draw(1, 5),
            ),
        )
        // Cell 2 is pair 0's endpoint; pair 1's matching endpoint is 8.
        assertRejected(controller, ConnectPairsAction.Draw(1, 2), ConnectPairsRejection.CELL_OCCUPIED)
    }

    @Test
    fun `stepping onto the matching endpoint completes the pair`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1)))
        val result = controller.dispatch(ConnectPairsAction.Draw(0, 2))
        assertTrue(result.accepted)
        assertEquals(listOf(0, 1, 2), result.state.paths[0])
        assertEquals(null, result.state.activePair)
        assertEquals(Outcome.RUNNING, result.state.outcome)
    }

    @Test
    fun `completed pairs reject further drawing`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1), ConnectPairsAction.Draw(0, 2)))
        for (cell in listOf(0, 1, 2, 4)) {
            assertRejected(controller, ConnectPairsAction.Draw(0, cell), ConnectPairsRejection.ALREADY_CONNECTED)
        }
    }

    @Test
    fun `parallel in-progress paths are independent and switch the active pair`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1)))
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(1, 6)))
        assertEquals(listOf(0, 1), controller.state.paths[0])
        assertEquals(listOf(6), controller.state.paths[1])
        assertEquals(1, controller.state.activePair)
    }

    @Test
    fun `completing the last pair with every required cell covered wins`() {
        val controller = controller()
        dispatchAll(controller, fullSolution().dropLast(1))
        assertEquals(Outcome.RUNNING, controller.state.outcome)
        val result = controller.dispatch(fullSolution().last())
        assertTrue(result.accepted)
        assertEquals(Outcome.WON, result.state.outcome)
        assertEquals(fullSolution().size, result.state.movesMade)
    }

    @Test
    fun `all pairs connected but required cells uncovered keeps the game running until covered`() {
        val controller = controller()
        // Both pairs connected the short way leaves cells 3,4,5 uncovered.
        dispatchAll(
            controller,
            listOf(
                ConnectPairsAction.Draw(0, 0),
                ConnectPairsAction.Draw(0, 1),
                ConnectPairsAction.Draw(0, 2),
                ConnectPairsAction.Draw(1, 6),
                ConnectPairsAction.Draw(1, 7),
                ConnectPairsAction.Draw(1, 8),
            ),
        )
        assertEquals(Outcome.RUNNING, controller.state.outcome)
        // Redraw pair 1 through the uncovered middle; the game is not lost, only unfinished.
        dispatchAll(controller, listOf(ConnectPairsAction.Erase(1)))
        assertEquals(Outcome.RUNNING, controller.state.outcome)
        dispatchAll(
            controller,
            listOf(
                ConnectPairsAction.Draw(1, 6),
                ConnectPairsAction.Draw(1, 7),
                ConnectPairsAction.Draw(1, 4),
                ConnectPairsAction.Draw(1, 5),
                ConnectPairsAction.Draw(1, 8),
            ),
        )
        assertEquals(Outcome.WON, controller.state.outcome)
    }

    @Test
    fun `retrace steps back one cell and finally removes the path`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1)))
        val backOne = controller.dispatch(ConnectPairsAction.Retrace)
        assertTrue(backOne.accepted)
        assertEquals(listOf(0), backOne.state.paths[0])
        assertEquals(0, backOne.state.activePair)
        val backToStart = controller.dispatch(ConnectPairsAction.Retrace)
        assertTrue(backToStart.accepted)
        assertEquals(null, backToStart.state.paths[0])
        assertEquals(null, backToStart.state.activePair)
        assertRejected(controller, ConnectPairsAction.Retrace, ConnectPairsRejection.NOTHING_TO_RETRACE)
    }

    @Test
    fun `retrace without an active in-progress path is rejected`() {
        val controller = controller()
        assertRejected(controller, ConnectPairsAction.Retrace, ConnectPairsRejection.NOTHING_TO_RETRACE)
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1), ConnectPairsAction.Draw(0, 2)))
        // Completion clears the active pair; retrace cannot rewind a finished path.
        assertRejected(controller, ConnectPairsAction.Retrace, ConnectPairsRejection.NOTHING_TO_RETRACE)
    }

    @Test
    fun `erase removes an in-progress path and clears the active pair`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1)))
        val erased = controller.dispatch(ConnectPairsAction.Erase(0))
        assertTrue(erased.accepted)
        assertEquals(null, erased.state.paths[0])
        assertEquals(null, erased.state.activePair)
        assertRejected(controller, ConnectPairsAction.Retrace, ConnectPairsRejection.NOTHING_TO_RETRACE)
        // The pair can be started again afterwards.
        val restarted = controller.dispatch(ConnectPairsAction.Draw(0, 0))
        assertTrue(restarted.accepted)
        assertEquals(listOf(0), restarted.state.paths[0])
    }

    @Test
    fun `erase removes a completed path and allows redrawing from either endpoint`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1), ConnectPairsAction.Draw(0, 2)))
        val erased = controller.dispatch(ConnectPairsAction.Erase(0))
        assertTrue(erased.accepted)
        assertEquals(null, erased.state.paths[0])
        assertEquals(Outcome.RUNNING, erased.state.outcome)
        // Starting from the opposite endpoint is equally legal.
        val restarted = controller.dispatch(ConnectPairsAction.Draw(0, 2))
        assertTrue(restarted.accepted)
        assertEquals(listOf(2), restarted.state.paths[0])
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 1), ConnectPairsAction.Draw(0, 0)))
        assertEquals(listOf(2, 1, 0), controller.state.paths[0])
    }

    @Test
    fun `erasing a pathless or unknown pair is rejected`() {
        val controller = controller()
        assertRejected(controller, ConnectPairsAction.Erase(1), ConnectPairsRejection.NOTHING_TO_ERASE)
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0)))
        assertRejected(controller, ConnectPairsAction.Erase(1), ConnectPairsRejection.NOTHING_TO_ERASE)
        assertRejected(controller, ConnectPairsAction.Erase(5), ConnectPairsRejection.INVALID_PAIR)
    }

    @Test
    fun `erasing a non-active pair keeps the active pair drawing`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0)))
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(1, 6)))
        assertEquals(1, controller.state.activePair)
        val erased = controller.dispatch(ConnectPairsAction.Erase(0))
        assertTrue(erased.accepted)
        assertEquals(null, erased.state.paths[0])
        assertEquals(1, erased.state.activePair)
        assertEquals(listOf(6), erased.state.paths[1])
        // Retrace still applies to the surviving active path.
        val retracted = controller.dispatch(ConnectPairsAction.Retrace)
        assertTrue(retracted.accepted)
        assertEquals(null, retracted.state.paths[1])
        assertEquals(null, retracted.state.activePair)
    }

    @Test
    fun `terminal states reject every action without mutation`() {
        // A level always starts RUNNING; the saved WON state is supplied on restore.
        val won = state(
            paths = mapOf(0 to listOf(0, 1, 2), 1 to listOf(6, 7, 4, 5, 8)),
            outcome = Outcome.WON,
        )
        val controller = ConnectPairsMode().create(level(won.copy(outcome = Outcome.RUNNING)), won)
        for (action in listOf(
            ConnectPairsAction.Draw(0, 4),
            ConnectPairsAction.Draw(1, 6),
            ConnectPairsAction.Retrace,
            ConnectPairsAction.Erase(0),
        )) {
            assertRejected(controller, action, ConnectPairsRejection.GAME_FINISHED)
        }
        val step = controller.step()
        assertTrue(step.changes.isEmpty())
        assertSame(controller.state, step.state)
    }

    @Test
    fun `restore preserves an in-progress game exactly`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1)))
        val snapshot = controller.state
        assertEquals(2, snapshot.movesMade)

        val restored = ConnectPairsMode().create(level(state()), snapshot)
        assertSame(snapshot, restored.state)

        // Identical continuations produce identical results, including retrace and erase.
        val originalBack = controller.dispatch(ConnectPairsAction.Retrace)
        val restoredBack = restored.dispatch(ConnectPairsAction.Retrace)
        assertEquals(originalBack.accepted, restoredBack.accepted)
        assertTrue(restoredBack.accepted)
        assertEquals(originalBack.state, restoredBack.state)

        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 1)))
        dispatchAll(restored, listOf(ConnectPairsAction.Draw(0, 1)))
        assertEquals(controller.state, restored.state)

        val originalErase = controller.dispatch(ConnectPairsAction.Erase(0))
        val restoredErase = restored.dispatch(ConnectPairsAction.Erase(0))
        assertEquals(originalErase.state, restoredErase.state)

        // And both finish identically from there.
        dispatchAll(controller, fullSolution())
        dispatchAll(restored, fullSolution())
        assertEquals(controller.state, restored.state)
        assertEquals(Outcome.WON, restored.state.outcome)
    }

    @Test
    fun `restore preserves a terminal outcome verbatim without recomputing it`() {
        // Deliberately unfinished paths but a saved WON outcome: restore must keep it.
        val saved = state(outcome = Outcome.WON)
        val controller = ConnectPairsMode().create(level(state()), saved)
        assertEquals(Outcome.WON, controller.state.outcome)
        assertRejected(controller, ConnectPairsAction.Draw(0, 0), ConnectPairsRejection.GAME_FINISHED)
        assertRejected(controller, ConnectPairsAction.Retrace, ConnectPairsRejection.GAME_FINISHED)
        assertRejected(controller, ConnectPairsAction.Erase(0), ConnectPairsRejection.GAME_FINISHED)
    }

    @Test
    fun `restore rejects a state whose geometry does not match the level`() {
        val small = ConnectPairsState(
            width = 2,
            height = 2,
            blockedCells = emptySet(),
            endpoints = mapOf(0 to 0, 2 to 0),
            requiredCells = setOf(0, 1, 2, 3),
        )
        try {
            ConnectPairsMode().create(level(state()), small)
            throw AssertionError("expected IllegalArgumentException for mismatched geometry")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `step is a documented no-op for this fully discrete game`() {
        val controller = controller()
        dispatchAll(controller, listOf(ConnectPairsAction.Draw(0, 0), ConnectPairsAction.Draw(0, 1)))
        val before = controller.state
        val step = controller.step()
        assertTrue(step.changes.isEmpty())
        assertSame(before, step.state)
    }

    @Test
    fun `rejected actions never mutate state or the move count`() {
        val controller = controller(state(paths = mapOf(0 to listOf(0, 1)), activePair = 0))
        val before = controller.state
        val invalid = listOf(
            ConnectPairsAction.Draw(0, 9),
            ConnectPairsAction.Draw(0, -1),
            ConnectPairsAction.Draw(-1, 0),
            ConnectPairsAction.Draw(2, 4),
            ConnectPairsAction.Draw(0, 8),
            ConnectPairsAction.Draw(0, 5),
            ConnectPairsAction.Draw(1, 3),
            ConnectPairsAction.Draw(1, 0),
            ConnectPairsAction.Erase(1),
            ConnectPairsAction.Erase(4),
        )
        for (action in invalid) {
            val result = controller.dispatch(action)
            assertEquals("action must be rejected: $action", false, result.accepted)
            assertSame(before, result.state)
        }
        assertSame(before, controller.state)
        assertEquals(before.movesMade, controller.state.movesMade)
    }

    @Test
    fun `corrupt state snapshots are rejected on construction`() {
        val corrupt: List<Pair<String, () -> ConnectPairsState>> = listOf(
            "path through a blocked cell" to {
                state(blocked = setOf(4), paths = mapOf(0 to listOf(0, 1, 4)), activePair = 0)
            },
            "broken (non-adjacent) path" to {
                state(paths = mapOf(0 to listOf(0, 1, 3)))
            },
            "path not starting on its own endpoint" to {
                state(paths = mapOf(0 to listOf(1, 4)))
            },
            "paths sharing a cell" to {
                state(paths = mapOf(0 to listOf(0, 1, 4, 5, 2), 1 to listOf(6, 3, 4, 7, 8)))
            },
            "endpoint reached before the path ends" to {
                state(paths = mapOf(0 to listOf(0, 1, 2, 5, 8)))
            },
            "path revisiting a cell" to {
                state(paths = mapOf(0 to listOf(0, 1, 0)))
            },
            "active pair already complete" to {
                state(paths = mapOf(0 to listOf(0, 1, 2)), activePair = 0)
            },
            "active pair without a path" to {
                state(activePair = 0)
            },
            "active pair unknown" to {
                state(activePair = 5)
            },
            "endpoint on a blocked cell" to {
                state(blocked = setOf(0))
            },
            "pair with three endpoints" to {
                state(endpoints = mapOf(0 to 0, 2 to 0, 4 to 0, 6 to 1, 8 to 1))
            },
            "non-contiguous pair ids" to {
                state(endpoints = mapOf(0 to 0, 2 to 0, 6 to 2, 8 to 2))
            },
            "required cell blocked" to {
                state(blocked = setOf(3), required = setOf(3))
            },
            "degenerate board" to {
                state(width = 0, height = 3)
            },
        )
        for ((name, build) in corrupt) {
            try {
                build()
                throw AssertionError("expected IllegalArgumentException for: $name")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test
    fun `hand-built witness wins through the real controller`() {
        val witness = fullSolution().map { GameWitnessStep.Action(it) }
        val controller = ConnectPairsMode().create(level(state(), witness))
        for (step in level(state(), witness).witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue("witness action must be accepted: ${step.action}", result.accepted)
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        assertEquals(Outcome.WON, controller.state.outcome)
        assertEquals(listOf(0, 1, 2), controller.state.paths[0])
        assertEquals(listOf(6, 7, 4, 5, 8), controller.state.paths[1])
    }
}
