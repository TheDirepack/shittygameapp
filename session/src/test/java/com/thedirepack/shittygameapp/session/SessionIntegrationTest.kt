package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.GameMode
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.levelgen.SymmetricArtGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionIntegrationTest {
    private val registry = StandardGameRegistry.create()
    private val factory = DefaultSessionFactory()

    @Test
    fun `registry exposes every working game exactly once`() {
        val expected = setOf(
            "ant_art", "stack_sort", "arrow_escape", "block_exit", "shape_board",
            "tray_triples", "connect_pairs", "region_logic", "merge_drop",
            "parking_loop", "pixel_blaster", "cargo_sort", "sand_pits",
            "rope_release", "collect_run", "gate_battle", "crowd_lanes", "scene_fix", "node_capture",
        )
        assertEquals(expected, registry.games.keys)
        assertEquals(19, registry.games.size)
        expected.forEach { id ->
            val binding = registry.get(id)
            check(binding != null) { "missing binding $id" }
            assertEquals(id, binding.mode.id)
            assertEquals(1, binding.mode.rulesVersion)
            assertEquals(1, binding.generator.version)
        }
    }

    @Test
    fun `every registered mode creates and restores a session`() {
        for ((id, binding) in registry.games) {
            assertSessionRestores(binding, factory, id)
        }
    }

    @Test
    fun `finite witnesses win through the shared replayer`() {
        val endless = setOf("shape_board", "merge_drop")
        for ((id, binding) in registry.games) {
            if (id in endless) continue
            assertWitnessWins(binding, id)
        }
    }

    @Test
    fun `snapshot version mismatches fail instead of diverging`() {
        val binding = GameBinding(AntArtMode(), AntArtLevelGeneratorAdapter(SymmetricArtGenerator()))
        val session = factory.create(binding, 0)
        val snapshot = session.snapshot()
        assertThrows(IllegalArgumentException::class.java) {
            factory.create(binding, 0, restoredSnapshot = snapshot.copy(rulesVersion = 99))
        }
        assertThrows(IllegalArgumentException::class.java) {
            factory.create(binding, 0, restoredSnapshot = snapshot.copy(generatorVersion = 99))
        }
        assertThrows(IllegalArgumentException::class.java) {
            factory.create(binding, 0, seed = 99L, restoredSnapshot = snapshot)
        }
    }

    @Test
    fun `duplicate registrations are rejected`() {
        val binding = registry.get("stack_sort")!!
        assertThrows(IllegalArgumentException::class.java) {
            DefaultGameRegistry(listOf(binding, binding))
        }
    }

    @Test
    fun `completion is idempotent`() {
        val store = InMemoryProgressStore()
        val initial = store.load("ant_art")
        val first = store.recordCompletion(initial, "level-0")
        val second = store.recordCompletion(first, "level-0")
        assertEquals(first, second)
        assertEquals(1, second.levelCursor)
        assertEquals(setOf("level-0"), second.completedArtIds)
        assertEquals(second, store.load("ant_art"))
    }
}

private fun <S : ModeState, A, R> assertSessionRestores(
    binding: GameBinding<S, A, R>,
    factory: DefaultSessionFactory,
    id: String,
) {
    val session = factory.create(binding, levelIndex = 0)
    assertEquals(id, session.level.gameId)
    val snapshot = session.snapshot()
    val restored = factory.create(binding, levelIndex = 0, restoredSnapshot = snapshot)
    assertEquals("$id restore mismatch", snapshot.state, restored.controller.state)
}

private fun <S : ModeState, A, R> assertWitnessWins(
    binding: GameBinding<S, A, R>,
    id: String,
) {
    val level = binding.generator.generate(7L, 0)
    val report = WitnessReplayer.replay(binding.mode, level)
    assertTrue("$id: ${report.reason}", report.valid)
}
