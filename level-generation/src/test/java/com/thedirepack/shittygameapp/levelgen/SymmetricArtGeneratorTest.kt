package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SymmetricArtGeneratorTest {
    private val generator = SymmetricArtGenerator()

    @Test fun exposesStableIdentity() {
        assertEquals("symmetric", generator.id)
        assertEquals(1, generator.version)
    }

    @Test fun isDeterministicPerSeedAndConfig() {
        for (seed in 0L until 120L) assertEquals(generator.generate(seed), generator.generate(seed))
        GenerationTestSupport.forEachSweepConfig { config ->
            for (seed in 0L until 3L) assertEquals(generator.generate(seed, config), generator.generate(seed, config))
        }
    }

    @Test fun artIsHorizontallySymmetric() {
        for (seed in 0L until 200L) GenerationTestSupport.assertHorizontallySymmetric(generator.generate(seed).fullArt)
        GenerationTestSupport.forEachSweepConfig { config ->
            for (seed in 0L until 3L) {
                GenerationTestSupport.assertHorizontallySymmetric(generator.generate(seed, config).fullArt)
            }
        }
    }

    @Test fun buildsLegalSpecs() {
        for (seed in 0L until 200L) {
            val spec = generator.generate(seed)
            GenerationTestSupport.assertLegalSpec(spec, GenerationConfig(), generator.id, generator.version)
            GenerationTestSupport.assertNontrivialArt(spec)
        }
        GenerationTestSupport.forEachSweepConfig { config ->
            for (seed in 0L until 5L) {
                val spec = generator.generate(seed, config)
                GenerationTestSupport.assertLegalSpec(spec, config, generator.id, generator.version)
                GenerationTestSupport.assertNontrivialArt(spec)
            }
        }
    }

    @Test fun witnessReplayWinsAcrossManySeeds() {
        for (seed in 0L until 300L) {
            assertEquals("seed $seed", Outcome.WON, GenerationTestSupport.replay(generator.generate(seed)))
        }
        GenerationTestSupport.forEachSweepConfig { config ->
            for (seed in 0L until 5L) {
                val spec = generator.generate(seed, config)
                assertEquals("seed $seed config $config", Outcome.WON, GenerationTestSupport.replay(spec))
            }
        }
    }

    @Test fun rejectsInvalidConfigs() {
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, GenerationConfig(width = 2)) }
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, GenerationConfig(height = 17)) }
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, GenerationConfig(colorCount = 1)) }
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, GenerationConfig(colorCount = 7)) }
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, GenerationConfig(maxQuota = 0)) }
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, GenerationConfig(maxQuota = 9)) }
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, GenerationConfig(activeSlots = 0)) }
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, GenerationConfig(activeSlots = 9)) }
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, GenerationConfig(levelIndex = -1)) }
    }
}
