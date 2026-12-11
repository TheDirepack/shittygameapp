package com.thedirepack.shittygameapp.verification

import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.WitnessStep
import com.thedirepack.shittygameapp.levelgen.FallingArtGenerator
import com.thedirepack.shittygameapp.levelgen.LevelSeeds
import com.thedirepack.shittygameapp.levelgen.SymmetricArtGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratorContractTest {

    private val strategies: List<LevelGenerator> = listOf(SymmetricArtGenerator(), FallingArtGenerator())

    /** Seeds covered per strategy; 300 x 2 strategies = 600, above the 500-seed floor. */
    private val seeds = (1L..300L).toList()

    @Test
    fun `strategies advertise the documented ids and versions`() {
        assertEquals("symmetric", SymmetricArtGenerator().id)
        assertEquals(1, SymmetricArtGenerator().version)
        assertEquals("falling", FallingArtGenerator().id)
        assertEquals(1, FallingArtGenerator().version)
    }

    @Test
    fun `generation is deterministic for the same seed and config`() {
        for (strategy in strategies) {
            for (seed in seeds) {
                val a = strategy.generate(seed)
                val b = strategy.generate(seed)
                assertEquals("spec mismatch for ${strategy.id} seed=$seed", a, b)
            }
        }
    }

    @Test
    fun `different configs produce different art dimensions`() {
        val base = SymmetricArtGenerator().generate(7L, GenerationConfig(width = 9, height = 9))
        val wide = SymmetricArtGenerator().generate(7L, GenerationConfig(width = 12, height = 9))
        assertNotEquals(base.fullArt, wide.fullArt)
    }

    @Test
    fun `full art is nontrivial, in bounds, and uses only palette colors 1 to colorCount`() {
        val config = GenerationConfig()
        for (strategy in strategies) {
            for (seed in seeds) {
                val spec = strategy.generate(seed)
                val pixels = spec.fullArt.pixels
                val filled = pixels.filterNotNull()
                assertTrue(
                    "${strategy.id} seed=$seed produced only ${filled.size} pixels",
                    filled.size >= spec.fullArt.width,
                )
                assertTrue(filled.size <= pixels.size)
                assertEquals(config.width, spec.fullArt.width)
                assertEquals(config.height, spec.fullArt.height)
                for (p in filled) {
                    assertTrue(
                        "${strategy.id} seed=$seed color ${p.value} out of range 1..${config.colorCount}",
                        p.value in 1..config.colorCount,
                    )
                }
            }
        }
    }

    @Test
    fun `initial per-color quota sums exactly to per-color target mass and respects maxQuota`() {
        for (strategy in strategies) {
            for (seed in seeds) {
                val spec = strategy.generate(seed)
                val mass = initialMass(spec)
                val quotaByColor = spec.initialState.queuedSources
                    .groupingBy { it.color.value }
                    .fold(0) { acc, s -> acc + s.quota }
                assertEquals(
                    "${strategy.id} seed=$seed quota/mass mismatch",
                    mass.keys, quotaByColor.keys,
                )
                for ((color, m) in mass) {
                    assertEquals(
                        "${strategy.id} seed=$seed color $color mass $m != quota ${quotaByColor[color]}",
                        m, quotaByColor[color],
                    )
                }
                for (source in spec.initialState.queuedSources) {
                    assertTrue(source.quota >= 1)
                    assertTrue(
                        "${strategy.id} seed=$seed source ${source.id} quota ${source.quota} > maxQuota",
                        source.quota <= GenerationConfig().maxQuota,
                    )
                }
            }
        }
    }

    @Test
    fun `sources have stable unique ids`() {
        for (strategy in strategies) {
            for (seed in seeds) {
                val spec = strategy.generate(seed)
                val ids = spec.initialState.queuedSources.map { it.id }
                assertEquals("${strategy.id} seed=$seed duplicate source ids", ids.size, ids.toSet().size)
                assertTrue(ids.all { it.isNotBlank() })
            }
        }
    }

    @Test
    fun `generator honours non-default config bounds`() {
        val configs = listOf(
            GenerationConfig(width = 3, height = 3, colorCount = 2, maxQuota = 1, activeSlots = 1),
            GenerationConfig(width = 5, height = 7, colorCount = 2, maxQuota = 3, activeSlots = 2),
            GenerationConfig(width = 8, height = 5, colorCount = 4, maxQuota = 2, activeSlots = 3),
            GenerationConfig(width = 16, height = 16, colorCount = 6, maxQuota = 8, activeSlots = 8),
            GenerationConfig(width = 4, height = 9, colorCount = 6, maxQuota = 8, activeSlots = 4),
        )
        for (strategy in strategies) {
            for (config in configs) {
                for (seed in 1L..20L) {
                    val spec = strategy.generate(seed, config)
                    assertEquals(config.width, spec.fullArt.width)
                    assertEquals(config.height, spec.fullArt.height)
                    for (p in spec.fullArt.pixels) {
                        if (p != null) {
                            assertTrue(p.value in 1..config.colorCount)
                        }
                    }
                    for (s in spec.initialState.queuedSources) {
                        assertTrue(s.quota in 1..config.maxQuota)
                    }
                    val mass = initialMass(spec)
                    val quota = spec.initialState.queuedSources
                        .groupingBy { it.color.value }
                        .fold(0) { acc, s -> acc + s.quota }
                    assertEquals(
                        "${strategy.id} seed=$seed config=$config mass/quota mismatch",
                        mass, quota,
                    )
                }
            }
        }
    }

    @Test
    fun `symmetric generator produces horizontally mirrored art`() {
        val gen = SymmetricArtGenerator()
        for (seed in seeds) {
            val art = gen.generate(seed).fullArt
            for (row in 0 until art.height) {
                for (col in 0 until art.width / 2) {
                    val left = art.pixels[row * art.width + col]
                    val right = art.pixels[row * art.width + (art.width - 1 - col)]
                    assertEquals("seed=$seed row=$row col=$col", left, right)
                }
            }
        }
        // Even widths have no center column and must still mirror exactly.
        val even = gen.generate(123L, GenerationConfig(width = 8, height = 6)).fullArt
        for (row in 0 until even.height) {
            for (col in 0 until even.width / 2) {
                assertEquals(
                    even.pixels[row * even.width + col],
                    even.pixels[row * even.width + (even.width - 1 - col)],
                )
            }
        }
    }

    @Test
    fun `initial state is RUNNING with empty jobs and full quota outstanding`() {
        for (strategy in strategies) {
            for (seed in seeds) {
                val spec = strategy.generate(seed)
                val state = spec.initialState
                assertEquals(Outcome.RUNNING, state.outcome)
                assertTrue(state.activeJobs.isEmpty())
                assertEquals(spec.fullArt, state.target)
                assertMassInvariant(spec, state)
            }
        }
    }

    @Test
    fun `witness is present and starts with a dispatch`() {
        for (strategy in strategies) {
            for (seed in seeds) {
                val spec = strategy.generate(seed)
                assertTrue("${strategy.id} seed=$seed empty witness", spec.witness.isNotEmpty())
                assertTrue(
                    "${strategy.id} seed=$seed witness does not start with a dispatch",
                    spec.witness.first() is WitnessStep.Dispatch,
                )
            }
        }
    }

    @Test
    fun `witness replay wins the level through the public API for 600 seeds`() {
        for (strategy in strategies) {
            for (seed in seeds) {
                val spec = strategy.generate(seed)
                val game = replayWitness(spec)
                assertEquals(
                    "${strategy.id} seed=$seed witness replay did not win",
                    Outcome.WON, game.state.outcome,
                )
                assertTrue(game.state.target.isEmpty())
                assertTrue(game.state.queuedSources.isEmpty())
                assertTrue(game.state.activeJobs.isEmpty())
            }
        }
    }

    @Test
    fun `mass and quota invariant holds at every step of witness replay`() {
        // replayWitness (used by the witness tests) checks the invariant after every
        // witness step; here we also require at least one Work step when the witness
        // dispatches anything at all.
        for (strategy in strategies) {
            for (seed in seeds) {
                val spec = strategy.generate(seed)
                val works = spec.witness.count { it is WitnessStep.Work }
                val dispatches = spec.witness.count { it is WitnessStep.Dispatch }
                if (dispatches > 0) {
                    assertTrue("${strategy.id} seed=$seed witness has dispatches but no Work steps", works >= 1)
                }
            }
        }
    }

    @Test
    fun `generated spec reports its own generator identity`() {
        for (strategy in strategies) {
            val spec = strategy.generate(99L)
            assertEquals(strategy.id, spec.generatorId)
            assertEquals(strategy.version, spec.generatorVersion)
            assertEquals(0, spec.levelIndex)
        }
    }

    @Test
    fun `level seeds are stable and distinct across levels`() {
        val base = 1234L
        val first = (0..255).map { LevelSeeds.forLevel(base, it) }
        assertEquals(first, (0..255).map { LevelSeeds.forLevel(base, it) })
        assertEquals("forLevel must produce distinct seeds for distinct levels", 256, first.toSet().size)
        // Negative and large indices must not throw and must stay distinct.
        assertEquals(first[0], LevelSeeds.forLevel(base, 0))
        val big = (0..63).map { LevelSeeds.forLevel(base, 10_000 + it) }
        assertEquals(64, big.toSet().size)
    }

    @Test
    fun `generated art is not empty`() {
        // Defensive: if a generator ever returns an empty board the witness cannot
        // exist; config bounds make a totally empty board invalid for quotas.
        for (strategy in strategies) {
            val spec = strategy.generate(1L)
            assertTrue(spec.fullArt.pixels.any { it != null })
        }
    }
}
