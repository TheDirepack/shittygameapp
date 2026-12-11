package com.thedirepack.shittygameapp.levelgen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelSeedsTest {
    private val bases = longArrayOf(0L, 1L, -1L, 42L, Long.MIN_VALUE, Long.MAX_VALUE, 20260610L)

    @Test fun exposesStableSeedsForRepeatedCalls() {
        for (base in bases) {
            for (levelIndex in intArrayOf(0, 1, 7, 12345, Int.MAX_VALUE)) {
                val seed = LevelSeeds.forLevel(base, levelIndex)
                repeat(3) { assertEquals("base $base level $levelIndex", seed, LevelSeeds.forLevel(base, levelIndex)) }
            }
        }
    }

    @Test fun yieldsDistinctSeedsPerLevelIndex() {
        for (base in bases) {
            val seen = HashSet<Long>(64_000)
            for (levelIndex in 0 until 64_000) {
                assertTrue("collision at base $base level $levelIndex", seen.add(LevelSeeds.forLevel(base, levelIndex)))
            }
            assertEquals(64_000, seen.size)
        }
    }

    @Test fun rejectsNegativeLevelIndex() {
        assertThrows(IllegalArgumentException::class.java) { LevelSeeds.forLevel(1L, -1) }
    }

    @Test fun derivedSeedsProduceDistinctLevels() {
        val generator = SymmetricArtGenerator()
        val base = 20260610L
        val specs = (0 until 64).map { index -> generator.generate(LevelSeeds.forLevel(base, index)) }
        assertEquals(64, specs.map { it.seed }.distinct().size)
        assertEquals(64, specs.distinct().size)
    }
}
