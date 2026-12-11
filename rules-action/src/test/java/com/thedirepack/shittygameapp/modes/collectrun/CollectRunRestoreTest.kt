package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.RejectionReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectRunRestoreTest {

    private val mode: GameMode<CollectRunState, CollectRunAction, CollectRunChange> = CollectRunMode()

    private fun fixtureLevel(): GameLevel<CollectRunState, CollectRunAction> {
        val state = CollectRunFixtures.state(
            walls = setOf(Cell(3, 1)),
            pickups = listOf(
                CollectRunFixtures.pickup("p1", 4.5, 2.5),
                CollectRunFixtures.pickup("p2", 4.5, 4.5),
            ),
            player = CollectRunFixtures.playerAt(1.5, 2.5),
        )
        return GameLevel<CollectRunState, CollectRunAction>(
            gameId = "collect_run",
            rulesVersion = 1,
            generatorId = "collect_run",
            generatorVersion = 1,
            seed = 42L,
            levelIndex = 0,
            initialState = state,
            witness = emptyList(),
        )
    }

    private fun script(controller: CollectRunController, steps: Int): List<CollectRunState> {
        val trace = mutableListOf(controller.state)
        controller.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))
        repeat(steps) {
            controller.step()
            trace.add(controller.state)
        }
        return trace
    }

    @Test
    fun `restored controller reproduces the exact remaining trajectory`() {
        val level = fixtureLevel()

        val original = mode.create(level) as CollectRunController
        val originalTrace = script(original, 4)

        val rewound = mode.create(level) as CollectRunController
        script(rewound, 2)
        val restored = mode.create(level, rewound.state) as CollectRunController

        // First restored step must equal third original state, etc.
        var cursor = restored
        for (expected in originalTrace.drop(3)) {
            cursor.step()
            assertEquals(expected, cursor.state)
        }
    }

    @Test
    fun `restored state preserves intent tick and pickup progress`() {
        val level = fixtureLevel()
        val game = mode.create(level) as CollectRunController
        game.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))
        game.step()
        val snapshot = game.state

        val restored = mode.create(level, snapshot) as CollectRunController

        assertEquals(snapshot, restored.state)
        assertEquals(CollectRunDirection.RIGHT, restored.state.player.intent)
        assertEquals(1L, restored.state.tick)
        assertEquals(2, restored.state.pickups.size)
    }

    @Test
    fun `restoring a terminal state keeps it terminal and identical`() {
        val level = fixtureLevel()
        val game = mode.create(level) as CollectRunController
        game.dispatch(CollectRunAction.SetIntent(CollectRunDirection.RIGHT))
        repeat(4) { game.step() } // walk into p1 / p2 area; force win below regardless

        // Force a terminal snapshot by collecting everything directly.
        var s = game.state
        val collectedAll = s.pickups.map { it.copy(collected = true) }
        s = s.copy(pickups = collectedAll, outcome = Outcome.WON)

        val restored = mode.create(level, s) as CollectRunController

        assertEquals(s, restored.state)
        val rejected = restored.dispatch(CollectRunAction.SetIntent(CollectRunDirection.DOWN))
        assertFalse(rejected.accepted)
        assertEquals(RejectionReason.GAME_FINISHED.name, rejected.rejectionCode)
        assertTrue(restored.step().changes.isEmpty())
        assertEquals(s, restored.state)
    }

    @Test
    fun `restore rejects a pickup set that does not match the level`() {
        val level = fixtureLevel()
        val foreign = level.initialState.copy(
            pickups = level.initialState.pickups.map { it.copy(id = it.id + "x") },
        )

        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            mode.create(level, foreign)
        }
    }

    @Test
    fun `restore rejects a different board size`() {
        val level = fixtureLevel()
        val wrongSize = level.initialState.copy(width = level.initialState.width + 1)

        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            mode.create(level, wrongSize)
        }
    }

    @Test
    fun `restoring mid-witness from a generated level reproduces the remaining trajectory`() {
        val generator = CollectRunGenerator()
        val level = generator.generate(555L, 2)

        // Full replay, recording the state after every Work step.
        val fullReplay = mode.create(level) as CollectRunController
        val fullTrace = mutableListOf<CollectRunState>()
        for (step in level.witness) {
            when (step) {
                is com.thedirepack.shittygameapp.core.GameWitnessStep.Action -> fullReplay.dispatch(step.action)
                com.thedirepack.shittygameapp.core.GameWitnessStep.Work -> {
                    fullReplay.step()
                    fullTrace.add(fullReplay.state)
                }
            }
        }
        assertEquals(Outcome.WON, fullReplay.state.outcome)

        // Rewind to halfway through the witness and finish from the snapshot.
        val rewound = mode.create(level) as CollectRunController
        val halfIndex = level.witness.size / 2
        for (step in level.witness.take(halfIndex)) {
            when (step) {
                is com.thedirepack.shittygameapp.core.GameWitnessStep.Action -> rewound.dispatch(step.action)
                com.thedirepack.shittygameapp.core.GameWitnessStep.Work -> rewound.step()
            }
        }
        val snapshot = rewound.state
        val restored = mode.create(level, snapshot) as CollectRunController
        assertEquals(snapshot, restored.state)

        val restoredTrace = mutableListOf<CollectRunState>()
        for (step in level.witness.drop(halfIndex)) {
            when (step) {
                is com.thedirepack.shittygameapp.core.GameWitnessStep.Action -> restored.dispatch(step.action)
                com.thedirepack.shittygameapp.core.GameWitnessStep.Work -> {
                    restored.step()
                    restoredTrace.add(restored.state)
                }
            }
        }
        assertEquals(fullTrace.takeLast(restoredTrace.size), restoredTrace)
        assertEquals(Outcome.WON, restored.state.outcome)
    }
}
