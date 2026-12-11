package com.thedirepack.shittygameapp.verification

import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.WitnessStep
import com.thedirepack.shittygameapp.levelgen.FallingArtGenerator
import com.thedirepack.shittygameapp.levelgen.SymmetricArtGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contract of the generated [com.thedirepack.shittygameapp.core.LevelSpec] across
 * level indices. The session layer builds ant-art levels at arbitrary indices
 * (`DefaultSessionFactory` regenerates them from a snapshot's seed and index), so
 * the index must be echoed exactly, the level must stay legal at any index, and the
 * art must stay a pure function of the seed and dimensions.
 */
class ArtLevelIndexContractTest {

    private val strategies: List<LevelGenerator> = listOf(SymmetricArtGenerator(), FallingArtGenerator())

    private val seeds = (1L..40L).toList()

    private val indices = intArrayOf(0, 1, 2, 5, 37, 128, 1000)

    @Test
    fun `specs at any index are legal, winnable, and echo their identity`() {
        for (strategy in strategies) {
            for (seed in seeds.take(12)) {
                for (levelIndex in indices) {
                    val spec = strategy.generate(seed, GenerationConfig(levelIndex = levelIndex))
                    assertEquals("${strategy.id} seed=$seed index=$levelIndex", seed, spec.seed)
                    assertEquals(
                        "${strategy.id} seed=$seed index=$levelIndex index echo",
                        levelIndex, spec.levelIndex,
                    )
                    assertEquals(strategy.id, spec.generatorId)
                    assertEquals(strategy.version, spec.generatorVersion)
                    assertEquals(Outcome.RUNNING, spec.initialState.outcome)
                    assertEquals(spec.fullArt, spec.initialState.target)
                    assertTrue("${strategy.id} seed=$seed index=$levelIndex empty witness", spec.witness.isNotEmpty())
                    assertTrue(
                        "${strategy.id} seed=$seed index=$levelIndex witness must start with a dispatch",
                        spec.witness.first() is WitnessStep.Dispatch,
                    )
                    assertMassInvariant(spec, spec.initialState)
                    val game = replayWitness(spec)
                    assertEquals(
                        "${strategy.id} seed=$seed index=$levelIndex witness must win",
                        Outcome.WON, game.state.outcome,
                    )
                }
            }
        }
    }

    @Test
    fun `art and plan depend only on seed and dimensions, not the level index`() {
        for (strategy in strategies) {
            for (seed in seeds) {
                val base = strategy.generate(seed, GenerationConfig(levelIndex = 0))
                for (levelIndex in intArrayOf(1, 3, 9, 64)) {
                    val shifted = strategy.generate(seed, GenerationConfig(levelIndex = levelIndex))
                    assertEquals(
                        "${strategy.id} seed=$seed art changed with index $levelIndex",
                        base.fullArt, shifted.fullArt,
                    )
                    assertEquals(
                        "${strategy.id} seed=$seed initial state changed with index $levelIndex",
                        base.initialState, shifted.initialState,
                    )
                    assertEquals(
                        "${strategy.id} seed=$seed witness changed with index $levelIndex",
                        base.witness, shifted.witness,
                    )
                    assertEquals(
                        "${strategy.id} seed=$seed index echo",
                        levelIndex, shifted.levelIndex,
                    )
                }
            }
        }
    }

    @Test
    fun `different seeds still produce different plans at the same index`() {
        for (strategy in strategies) {
            val plans = seeds.take(24).map { strategy.generate(it, GenerationConfig(levelIndex = 3)).initialState }
            assertEquals(
                "${strategy.id} seeds collapsed into one plan",
                plans.size, plans.distinct().size,
            )
        }
        // Distinct plans are not only distinct ids: the queued source mass differs too.
        for (strategy in strategies) {
            val masses = seeds.take(24).map {
                strategy.generate(it, GenerationConfig(levelIndex = 0)).initialState.queuedSources.sumOf { s -> s.quota }
            }
            assertTrue("${strategy.id} all plans share one total quota: ${masses.toSet()}", masses.distinct().size > 1)
        }
    }

    @Test
    fun `index independence does not make two different levels look identical`() {
        for (strategy in strategies) {
            val a = strategy.generate(7L, GenerationConfig(levelIndex = 0))
            val b = strategy.generate(7L, GenerationConfig(levelIndex = 4))
            assertNotEquals("level index is not part of the identity", a, b)
            assertEquals(a.seed, b.seed)
            assertTrue(a.fullArt == b.fullArt && a.initialState == b.initialState)
        }
    }
}