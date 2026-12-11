package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.WitnessStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WitnessRestoreTest {
    @Test fun everyWitnessPrefixRestoresTheSameNextTransition() {
        val generators: List<LevelGenerator> = listOf(SymmetricArtGenerator(), FallingArtGenerator())
        val seeds = listOf(Long.MIN_VALUE, -1L, 0L, Long.MAX_VALUE)
        val configs = listOf(
            GenerationConfig(levelIndex = 0, width = 3, height = 3, colorCount = 2, maxQuota = 1, activeSlots = 1),
            GenerationConfig(levelIndex = 137, width = 9, height = 9, colorCount = 3, maxQuota = 4, activeSlots = 2),
            GenerationConfig(levelIndex = Int.MAX_VALUE, width = 16, height = 16, colorCount = 6, maxQuota = 8, activeSlots = 8),
        )
        for (generator in generators) for (seed in seeds) for (config in configs) {
            val context = "${generator.id}, seed=$seed, config=$config"
            val spec = generator.generate(seed, config)
            assertEquals(context, spec, generator.generate(seed, config))
            GenerationTestSupport.assertLegalSpec(spec, config, generator.id, generator.version)
            val game = AntArtGame(spec)
            for ((index, step) in spec.witness.withIndex()) {
                val restored = AntArtGame(spec, game.state)
                assertEquals("$context prefix=$index", game.state, restored.state)
                when (step) {
                    is WitnessStep.Dispatch -> {
                        val original = game.dispatch(step.sourceId)
                        assertTrue("$context prefix=$index dispatch rejected", original.accepted)
                        assertEquals("$context prefix=$index", original, restored.dispatch(step.sourceId))
                    }
                    WitnessStep.Work -> {
                        val original = game.step()
                        assertEquals("$context prefix=$index", 1, original.removals.size)
                        assertEquals("$context prefix=$index", original, restored.step())
                    }
                }
            }
            assertEquals(context, Outcome.WON, game.state.outcome)
        }
    }
}
