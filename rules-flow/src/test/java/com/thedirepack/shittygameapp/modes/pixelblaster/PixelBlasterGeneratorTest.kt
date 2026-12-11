package com.thedirepack.shittygameapp.modes.pixelblaster

import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterTestSupport.replay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelBlasterGeneratorTest {

    private val generator = PixelBlasterGenerator()

    @Test
    fun `exposes stable identity`() {
        assertEquals("pixel_blaster", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `is deterministic per seed and level index`() {
        for (seed in 1L..100L) {
            assertEquals("seed $seed level 0", generator.generate(seed, 0), generator.generate(seed, 0))
            assertEquals("seed $seed level 3", generator.generate(seed, 3), generator.generate(seed, 3))
        }
    }

    @Test
    fun `level identity and contract hold`() {
        val level = generator.generate(42L, 0)
        assertEquals("pixel_blaster", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("pixel_blaster", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(42L, level.seed)
        assertEquals(0, level.levelIndex)
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
        assertEquals(level.initialState.target.width, level.initialState.belt.size)
        assertTrue(level.initialState.queuedBlasters.isNotEmpty())
        assertTrue(level.initialState.belt.all { it == null })
    }

    @Test
    fun `per-color ammo exactly matches per-color target mass`() {
        for (seed in 1L..150L) {
            val level = generator.generate(seed, (seed % 3).toInt())
            val mass = level.initialState.target.pixels
                .filterNotNull()
                .groupingBy { it.value }
                .eachCount()
            val ammo = level.initialState.queuedBlasters
                .groupBy { it.color.value }
                .mapValues { (_, blasters) -> blasters.sumOf { it.ammo } }
            assertEquals("seed $seed per-color mass/ammo mismatch", mass, ammo)
        }
    }

    @Test
    fun `blasters are finite and individually bounded`() {
        for (seed in 1L..150L) {
            val level = generator.generate(seed, 0)
            assertTrue(level.initialState.queuedBlasters.all { it.ammo in 1..6 })
        }
    }

    @Test
    fun `witness is present and reaches a legal win through the real controller`() {
        for (seed in 1L..150L) {
            val level = generator.generate(seed, (seed % 2).toInt())
            assertTrue("seed $seed: empty witness", level.witness.isNotEmpty())
            assertEquals("seed $seed: witness did not win", Outcome.WON, replay(level))
        }
    }

    @Test
    fun `different level indices produce different levels`() {
        assertNotEquals(generator.generate(5L, 0), generator.generate(5L, 1))
    }

    @Test
    fun `no ammo is required for absent colors`() {
        for (seed in 1L..50L) {
            val level = generator.generate(seed, 0)
            val presentColors = level.initialState.target.pixels.filterNotNull().map { it.value }.toSet()
            val blasterColors = level.initialState.queuedBlasters.map { it.color.value }.toSet()
            assertTrue(blasterColors.all { it in presentColors })
        }
    }
}
