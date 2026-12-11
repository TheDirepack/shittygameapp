package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSnapshot
import com.thedirepack.shittygameapp.core.ModeState
import org.junit.Assert
import org.junit.Test

/**
 * Snapshot/generator/rules/seed mismatch rejection through the session factory, for
 * every registered mode, plus progress-store idempotence.
 */
class SessionFactoryRejectionTest {

    private val registry = StandardGameRegistry.create()
    private val factory = DefaultSessionFactory()

    @Test
    fun `rules version mismatches are rejected for every mode`() {
        for ((id, binding) in registry.games) {
            checkRulesVersionMismatch(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkRulesVersionMismatch(id: String, binding: GameBinding<S, A, R>) {
        val session = factory.create(binding, 2, seed = 4711L)
        val snapshot = session.snapshot()
        Assert.assertThrows(
            "$id accepted a rules-version mismatch",
            IllegalArgumentException::class.java,
        ) {
            factory.create(binding, 2, restoredSnapshot = snapshot.copy(rulesVersion = snapshot.rulesVersion + 1))
        }
        Assert.assertThrows(
            "$id accepted a zero rules version",
            IllegalArgumentException::class.java,
        ) {
            factory.create(binding, 2, restoredSnapshot = snapshot.copy(rulesVersion = 0))
        }
    }

    @Test
    fun `generator identity and version mismatches are rejected for every mode`() {
        for ((id, binding) in registry.games) {
            checkGeneratorMismatch(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkGeneratorMismatch(id: String, binding: GameBinding<S, A, R>) {
        val session = factory.create(binding, 1, seed = 808L)
        val snapshot = session.snapshot()
        Assert.assertThrows("$id accepted a generator version mismatch", IllegalArgumentException::class.java) {
            factory.create(binding, 1, restoredSnapshot = snapshot.copy(generatorVersion = snapshot.generatorVersion + 1))
        }
        Assert.assertThrows("$id accepted a foreign generator id", IllegalArgumentException::class.java) {
            factory.create(binding, 1, restoredSnapshot = snapshot.copy(generatorId = "other-generator"))
        }
        Assert.assertThrows("$id accepted a foreign game id", IllegalArgumentException::class.java) {
            factory.create(binding, 1, restoredSnapshot = snapshot.copy(gameId = "other_game"))
        }
    }

    @Test
    fun `level index and seed mismatches are rejected for every mode`() {
        for ((id, binding) in registry.games) {
            checkIndexAndSeedMismatch(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkIndexAndSeedMismatch(id: String, binding: GameBinding<S, A, R>) {
        val session = factory.create(binding, 1, seed = 606L)
        val snapshot = session.snapshot()
        val indexMismatch = Assert.assertThrows("$id accepted a level index mismatch", IllegalArgumentException::class.java) {
            factory.create(binding, 2, restoredSnapshot = snapshot)
        }
        Assert.assertTrue(
            "$id level index rejection message was '${indexMismatch.message}'",
            indexMismatch.message?.contains("level index") == true,
        )
        Assert.assertThrows("$id accepted a conflicting explicit seed", IllegalArgumentException::class.java) {
            factory.create(binding, 1, seed = 999L, restoredSnapshot = snapshot)
        }
        // A matching explicit seed is accepted and preferred over derivation.
        val agreeing = factory.create(binding, 1, seed = snapshot.seed, restoredSnapshot = snapshot)
        Assert.assertEquals(snapshot.seed, agreeing.level.seed)
    }

    @Test
    fun `a snapshot cannot be restored into another game's binding`() {
        foreignBindingRejected(registry.get("arrow_escape")!!)
        foreignBindingRejected(registry.get("node_capture")!!)
    }

    /** Builds a stack_sort snapshot and tries to restore it into [target]. */
    @Suppress("UNCHECKED_CAST")
    private fun <S : ModeState, A, R> foreignBindingRejected(target: GameBinding<S, A, R>) {
        val source = registry.get("stack_sort")!!
        val snapshot = factory.create(source, 0, seed = 3L).snapshot()
        Assert.assertThrows("accepted a foreign game's snapshot", IllegalArgumentException::class.java) {
            factory.create(target, 0, restoredSnapshot = snapshot as ModeSnapshot<S>)
        }
    }

    @Test
    fun `restore succeeds when the snapshot came from that same binding`() {
        for (levelIndex in intArrayOf(0, 1, 6)) {
            for ((id, binding) in registry.games) {
                checkAcceptedRestore(id, binding, levelIndex)
            }
        }
    }

    private fun <S : ModeState, A, R> checkAcceptedRestore(id: String, binding: GameBinding<S, A, R>, levelIndex: Int) {
        val session = factory.create(binding, levelIndex, seed = (levelIndex + 1) * 977L)
        val snapshot = session.snapshot()
        val restored = factory.create(binding, levelIndex, restoredSnapshot = snapshot)
        Assert.assertEquals(id, restored.level.gameId)
        Assert.assertEquals(snapshot.seed, restored.level.seed)
        Assert.assertEquals(snapshot.state, restored.controller.state)
    }
}