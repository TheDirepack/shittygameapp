package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.ModeSnapshot
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert
import org.junit.Test

/**
 * Restores a snapshot at many witness prefixes — including the terminal one —
 * through the real session factory and the real controllers, and continues the
 * remaining witness on the restored controller.
 *
 * The invariant is exact: the state after k steps, captured in a snapshot and
 * restored through a fresh level regeneration, must equal the state the original
 * controller had at k steps, and the remaining witness must continue byte-for-byte
 * to the same terminal state as an uninterrupted replay.
 */
class SnapshotRestoreTest {

    private val registry = StandardGameRegistry.create()
    private val factory = DefaultSessionFactory()

    @Test
    fun `restoring at every witness prefix continues the witness exactly`() {
        for ((id, binding) in registry.games) {
            checkPrefixRestore(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkPrefixRestore(id: String, binding: GameBinding<S, A, R>) {
        for ((seed, levelIndex) in listOf(7L to 0, 202L to 3)) {
            val level = binding.generator.generate(seed, levelIndex)
            val reference = witnessStates(binding, level)
            for (prefix in restorePrefixes(level.witness.size)) {
                val expected = reference[prefix]
                // Play the prefix, snapshot through the real session, restore, finish.
                val session = factory.create(binding, levelIndex, seed = seed)
                session.controller.play(level.witness.take(prefix))
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex prefix=$prefix controller drifted from the reference run",
                    expected, session.controller.state,
                )
                val snapshot = session.snapshot()
                val restored: ModeSession<S, A, R> =
                    factory.create(binding, levelIndex, restoredSnapshot = snapshot)
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex prefix=$prefix restore was not exact",
                    expected, restored.controller.state,
                )
                val committed = restored.controller.play(level.witness.drop(prefix))
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex prefix=$prefix remaining witness diverged",
                    reference.last(), committed,
                )
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex prefix=$prefix restored session level mismatch",
                    level, restored.level,
                )
            }
        }
    }

    @Test
    fun `terminal snapshots restore to the same terminal state and stay terminal`() {
        for ((id, binding) in registry.games) {
            checkTerminalRestore(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkTerminalRestore(id: String, binding: GameBinding<S, A, R>) {
        for (seed in longArrayOf(7L, 31337L, -2024L)) {
            for (levelIndex in intArrayOf(0, 2, 5)) {
                val level = binding.generator.generate(seed, levelIndex)
                val session = factory.create(binding, levelIndex, seed = seed)
                val terminal = session.controller.play(level.witness)
                val snapshot = session.snapshot()
                val restored: ModeSession<S, A, R> =
                    factory.create(binding, levelIndex, restoredSnapshot = snapshot)
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex terminal restore diverged",
                    terminal, restored.controller.state,
                )
                val outcome = restored.controller.state.outcome
                if (outcome == Outcome.RUNNING) continue
                // A further step must not change a terminal outcome.
                restored.controller.step()
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex terminal outcome changed after restore",
                    outcome, restored.controller.state.outcome,
                )
                // Whatever a post-terminal step leaves behind (discrete games drain
                // buffered changes) must itself restore exactly and stay terminal.
                val afterStep = restored.snapshot()
                val afterRestore: ModeSession<S, A, R> =
                    factory.create(binding, levelIndex, restoredSnapshot = afterStep)
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex post-terminal snapshot did not restore",
                    afterStep.state, afterRestore.controller.state,
                )
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex post-terminal restore changed the outcome",
                    outcome, afterRestore.controller.state.outcome,
                )
                if (level.witness.isEmpty()) continue
                val firstAction = level.witness.firstOrNull { it is GameWitnessStep.Action<*> } ?: continue
                val before = restored.controller.state
                val result = restored.controller.dispatch((firstAction as GameWitnessStep.Action<A>).action)
                Assert.assertFalse(
                    "$id seed=$seed index=$levelIndex restored terminal controller accepted an action",
                    result.accepted,
                )
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex restored terminal controller mutated state",
                    before, restored.controller.state,
                )
                // Re-snapshotting the restored terminal state must round-trip again.
                val again = factory.create(binding, levelIndex, restoredSnapshot = restored.snapshot())
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex double restore diverged",
                    before, again.controller.state,
                )
            }
        }
    }

    @Test
    fun `restore after a mid-witness re-snapshot is stable`() {
        for ((id, binding) in registry.games) {
            checkDoubleHop(id, binding)
        }
    }

    /** Snapshots a mid-witness state, restores it, plays one more step, and restores again. */
    private fun <S : ModeState, A, R> checkDoubleHop(id: String, binding: GameBinding<S, A, R>) {
        val level = binding.generator.generate(909L, 4)
        if (level.witness.size < 3) return
        val half = level.witness.size / 2
        val reference = witnessStates(binding, level)
        val session = factory.create(binding, 4, seed = 909L)
        session.controller.play(level.witness.take(half))
        val first: ModeSnapshot<S> = session.snapshot()
        val restored: ModeSession<S, A, R> = factory.create(binding, 4, restoredSnapshot = first)
        Assert.assertEquals(reference[half], restored.controller.state)
        restored.controller.play(level.witness.drop(half).take(1))
        Assert.assertEquals(
            "$id step after restore diverged at index=$half",
            reference[half + 1], restored.controller.state,
        )
        val second = restored.snapshot()
        val third: ModeSession<S, A, R> = factory.create(binding, 4, restoredSnapshot = second)
        Assert.assertEquals(reference[half + 1], third.controller.state)
        third.controller.play(level.witness.drop(half + 1))
        Assert.assertEquals(reference.last(), third.controller.state)
    }

    @Test
    fun `restoring an earlier snapshot after the controller moved on`() {
        for ((id, binding) in registry.games) {
            checkStaleSnapshotRestore(id, binding)
        }
    }

    /**
     * A snapshot must capture the state, not an alias to it: playing on after taking
     * the snapshot cannot change what the snapshot restores.
     */
    private fun <S : ModeState, A, R> checkStaleSnapshotRestore(id: String, binding: GameBinding<S, A, R>) {
        val level = binding.generator.generate(1717L, 2)
        if (level.witness.size < 4) return
        val reference = witnessStates(binding, level)
        val prefix = level.witness.size / 2
        val session = factory.create(binding, 2, seed = 1717L)
        session.controller.play(level.witness.take(prefix))
        val snapshot = session.snapshot()
        // Move the original controller on by one more witness step.
        session.controller.play(level.witness.drop(prefix).take(1))
        Assert.assertEquals(
            "$id the controller advanced past the snapshot",
            reference[prefix + 1], session.controller.state,
        )
        val restored: ModeSession<S, A, R> =
            factory.create(binding, 2, restoredSnapshot = snapshot)
        Assert.assertEquals(
            "$id restoring a snapshot taken earlier leaked later state",
            reference[prefix], restored.controller.state,
        )
        Assert.assertNotEquals(
            "$id snapshot alias made the earlier state indistinguishable from the later one",
            reference[prefix + 1], restored.controller.state,
        )
    }

    @Test
    fun `restoring a fresh snapshot reproduces the untouched level`() {
        for ((id, binding) in registry.games) {
            checkFreshRestore(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkFreshRestore(id: String, binding: GameBinding<S, A, R>) {
        val session = factory.create(binding, 3, seed = 5150L)
        val restored: ModeSession<S, A, R> =
            factory.create(binding, 3, restoredSnapshot = session.snapshot())
        Assert.assertEquals(id, restored.level.gameId)
        Assert.assertEquals(session.level, restored.level)
        Assert.assertEquals(session.controller.state, restored.controller.state)
        // The untouched session and the restored session must agree step for step.
        val reference = witnessStates(binding, session.level)
        val replay = witnessStatesOn(restored.level, restored.controller)
        Assert.assertEquals("$id restored replay diverged from a fresh replay", reference, replay)
    }

    private fun <S : ModeState, A, R> witnessStatesOn(
        level: com.thedirepack.shittygameapp.core.GameLevel<S, A>,
        controller: com.thedirepack.shittygameapp.core.GameController<S, A, R>,
    ): List<S> {
        val states = mutableListOf(controller.state)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> controller.dispatch(step.action)
                GameWitnessStep.Work -> controller.step()
            }
            states += controller.state
        }
        return states
    }
}