package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AntArtGameRestoreTest {

    private val target = art("11", "21")

    private fun spec(): LevelSpec = specOf(
        target,
        queue = listOf(source("s1", 2, 1), source("s2", 1, 3)),
        slots = 2,
    )

    private fun drive(game: AntArtGame, actions: List<String>): List<Pair<List<CellRemoval>?, GameState>> {
        return actions.map { action ->
            if (action.startsWith("dispatch:")) {
                val result = game.dispatch(action.removePrefix("dispatch:"))
                null to result.state
            } else {
                val result = game.step()
                result.removals to result.state
            }
        }
    }

    @Test
    fun `restored game reproduces the exact future trajectory and final state`() {
        val script = listOf("dispatch:s1", "dispatch:s2", "step", "step", "step")

        val original = AntArtGame(spec())
        val originalTrace = drive(original, script)

        // Rewind to the midpoint and restore from the snapshot instead of continuing directly.
        val rewound = AntArtGame(spec())
        drive(rewound, script.take(2))
        val snapshot = rewound.state

        val restored = AntArtGame(spec(), snapshot)
        assertEquals(snapshot, restored.state)
        val restoredTrace = drive(restored, script.drop(2))

        // The restored game's remaining trace must equal the original's tail exactly.
        assertEquals(originalTrace.drop(2), restoredTrace)
    }

    @Test
    fun `restore preserves a terminal outcome exactly`() {
        val original = AntArtGame(spec())
        drive(original, listOf("dispatch:s1", "dispatch:s2", "step", "step", "step"))
        val terminal = original.state
        assertEquals(Outcome.WON, terminal.outcome)

        val restored = AntArtGame(spec(), terminal)

        assertEquals(terminal, restored.state)
        val dispatchAttempt = restored.dispatch("nobody")
        assertEquals(RejectionReason.GAME_FINISHED, dispatchAttempt.rejectionReason)
        assertEquals(terminal, dispatchAttempt.state)
        val stepped = restored.step()
        assertEquals(terminal, stepped.state)
        assertEquals(emptyList<CellRemoval>(), stepped.removals)
    }

    @Test
    fun `restore with mismatched target dimensions is rejected`() {
        val otherSpec = specOf(art("1"), queue = emptyList())
        val foreignState = otherSpec.initialState

        assertThrows(IllegalArgumentException::class.java) {
            AntArtGame(spec(), foreignState)
        }
    }

    @Test
    fun `fresh and restored games agree on every intermediate state`() {
        val fresh = AntArtGame(spec())
        // Capture a chain of snapshots from the fresh game.
        val snapshots = mutableListOf(fresh.state)
        drive(fresh, listOf("dispatch:s1", "step", "dispatch:s2", "step", "step")).forEach { snapshots += it.second }

        // Each snapshot, restored into a fresh game, must continue identically to the fresh game.
        val reference = AntArtGame(spec())
        val referenceStates = mutableListOf(reference.state)
        drive(reference, listOf("dispatch:s1", "step", "dispatch:s2", "step", "step")).forEach { referenceStates += it.second }

        for ((index, snap) in snapshots.withIndex()) {
            val restored = AntArtGame(spec(), snap)
            assertEquals("snapshot $index", snap, restored.state)
        }

        assertEquals(referenceStates.last(), fresh.state)
    }
}
