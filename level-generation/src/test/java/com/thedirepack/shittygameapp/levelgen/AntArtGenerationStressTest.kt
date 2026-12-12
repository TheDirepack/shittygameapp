package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.LevelSpec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import com.thedirepack.shittygameapp.core.WitnessStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AntArtGenerationStressTest {

    private val generators: List<Pair<LevelGenerator, Boolean>> = listOf(
        SymmetricArtGenerator() to true,
        FallingArtGenerator() to false,
    )

    @Test
    fun bothGeneratorsSurviveABroadSeedSweep() {
        for ((generator, symmetric) in generators) {
            for (seed in 0L until 400L) {
                assertUsableLevel(generator.generate(seed), GenerationConfig(), generator, symmetric)
            }
            for (seed in longArrayOf(-1L, Long.MIN_VALUE, Long.MAX_VALUE, 9876543210123L)) {
                assertUsableLevel(generator.generate(seed), GenerationConfig(), generator, symmetric)
            }
        }
    }

    @Test
    fun extremeConfigsRemainBoundedAndWinnable() {
        val configs = listOf(
            GenerationConfig(levelIndex = 0, width = 3, height = 3, colorCount = 2, maxQuota = 1, activeSlots = 1),
            GenerationConfig(levelIndex = 7, width = 16, height = 16, colorCount = 6, maxQuota = 1, activeSlots = 1),
            GenerationConfig(levelIndex = 1, width = 16, height = 3, colorCount = 6, maxQuota = 8, activeSlots = 8),
            GenerationConfig(levelIndex = 2, width = 3, height = 16, colorCount = 3, maxQuota = 8, activeSlots = 2),
            GenerationConfig(levelIndex = 3, width = 5, height = 4, colorCount = 6, maxQuota = 3, activeSlots = 4),
            GenerationConfig(levelIndex = 4, width = 16, height = 16, colorCount = 2, maxQuota = 2, activeSlots = 3),
            GenerationConfig(levelIndex = 5, width = 4, height = 5, colorCount = 5, maxQuota = 5, activeSlots = 5),
        )
        for ((generator, symmetric) in generators) {
            for (config in configs) {
                for (seed in 0L until 25L) {
                    assertUsableLevel(generator.generate(seed, config), config, generator, symmetric)
                }
            }
        }
    }

    @Test
    fun everySizeAndPaletteExtremeIsWinnable() {
        for ((generator, _) in generators) {
            for (width in intArrayOf(3, 4, 5, 9, 16)) {
                for (height in intArrayOf(3, 4, 5, 9, 16)) {
                    val config = GenerationConfig(width = width, height = height, colorCount = 6, maxQuota = 1, activeSlots = 2)
                    for (seed in 0L until 6L) {
                        assertUsableLevel(generator.generate(seed, config), config, generator, true, false)
                    }
                }
            }
        }
    }

    @Test
    fun derivedLevelSeedsStaySolvableAcrossALongProgression() {
        val base = 20260610L
        for ((generator, symmetric) in generators) {
            for (levelIndex in intArrayOf(0, 1, 2, 5, 500, 100000)) {
                val seed = LevelSeeds.forLevel(base, levelIndex)
                val config = GenerationConfig(levelIndex = levelIndex)
                assertUsableLevel(generator.generate(seed, config), config, generator, symmetric)
            }
            val specs = (0 until 128).map { index ->
                generator.generate(LevelSeeds.forLevel(base, index))
            }
            assertEquals(128, specs.distinct().size)
        }
    }

    private fun assertUsableLevel(
        spec: LevelSpec,
        config: GenerationConfig,
        generator: LevelGenerator,
        symmetric: Boolean,
        checkSymmetric: Boolean = true,
    ) {
        val label = "${generator.id} seed=${spec.seed} config=$config"
        assertEquals(label, spec, generator.generate(spec.seed, config))
        GenerationTestSupport.assertLegalSpec(spec, config, generator.id, generator.version)
        GenerationTestSupport.assertNontrivialArt(spec)
        if (symmetric && checkSymmetric) {
            GenerationTestSupport.assertHorizontallySymmetric(spec.fullArt)
        }
        val mass = spec.fullArt.pixels.count { it != null }
        assertTrue(label, mass <= spec.fullArt.width * spec.fullArt.height)
        assertEquals(label, Outcome.WON, GenerationTestSupport.replay(spec))
    }
}