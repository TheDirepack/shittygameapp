package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelPlanBuilderTest {
    private val config =
        GenerationConfig(levelIndex = 5, width = 9, height = 9, colorCount = 3, maxQuota = 4, activeSlots = 5)

    @Test fun splitsQuotasExactly() {
        for (mass in 1..40) {
            for (maxQuota in 1..8) {
                val parts = LevelPlanBuilder.splitQuota(mass, maxQuota)
                assertEquals("sum for mass $mass", mass, parts.sum())
                assertEquals(
                    "source count for mass $mass quota $maxQuota",
                    (mass + maxQuota - 1) / maxQuota,
                    parts.size,
                )
                for (part in parts) {
                    assertTrue("part $part of mass $mass quota $maxQuota", part in 1..maxQuota)
                }
                assertEquals("non-increasing split for mass $mass", parts, parts.sortedDescending())
            }
        }
    }

    @Test fun rejectsEmptyArt() {
        assertThrows(IllegalArgumentException::class.java) {
            LevelPlanBuilder.build(PixelGrid.empty(3, 3), 1L, config, "test", 1)
        }
    }

    @Test fun rejectsColorsOutsidePalette() {
        val pixels = MutableList<ColorId?>(9) { null }
        pixels[4] = ColorId(config.colorCount + 1)
        assertThrows(IllegalArgumentException::class.java) {
            LevelPlanBuilder.build(PixelGrid(3, 3, pixels.toList()), 1L, config, "test", 1)
        }
    }

    @Test fun buildsWinnableLevelsForAdversarialArt() {
        val checker = checkerboard(5)
        val nestedRings = gridOf(listOf("AAAAA", "ABBBA", "ABABA", "ABBBA", "AAAAA"), mapOf('A' to 1, 'B' to 2))
        val threeRings = gridOf(
            listOf("AAAAAAA", "ABBBBBA", "ABCCCBA", "ABCACBA", "ABCCCBA", "ABBBBBA", "AAAAAAA"),
            mapOf('A' to 1, 'B' to 2, 'C' to 3),
        )
        val singlePixel = gridOf(listOf("...", ".A.", "..."), mapOf('A' to 1))
        val singleColor = gridOf(listOf("AA", "AA"), mapOf('A' to 1))
        val holed = gridOf(listOf("A.A", "ABA", "A.A"), mapOf('A' to 1, 'B' to 2))
        val stripes = gridOf(listOf("ABABAB", "ABABAB", "ABABAB", "ABABAB"), mapOf('A' to 1, 'B' to 2))
        val arts = listOf(checker, nestedRings, threeRings, singlePixel, singleColor, holed, stripes)
        for (art in arts) {
            val artConfig = config.copy(colorCount = maxOf(2, art.pixels.filterNotNull().maxOf { it.value }))
            val spec = LevelPlanBuilder.build(art, 987654321L, artConfig, "test", 3, horizontallySymmetric = true)
            GenerationTestSupport.assertLegalSpec(spec, artConfig, "test", 3)
            assertEquals("adversarial art must replay to a win", Outcome.WON, GenerationTestSupport.replay(spec))
        }
    }

    @Test fun mirrorBuildKeepsTheArtSymmetric() {
        val art = gridOf(
            listOf("AAAAAAA", "ABBBBBA", "ABCCCBA", "ABCACBA", "ABCCCBA", "ABBBBBA", "AAAAAAA"),
            mapOf('A' to 1, 'B' to 2, 'C' to 3),
        )
        val spec = LevelPlanBuilder.build(art, 42L, config.copy(colorCount = 3), "test", 1, horizontallySymmetric = true)
        GenerationTestSupport.assertHorizontallySymmetric(spec.fullArt)
        assertEquals(Outcome.WON, GenerationTestSupport.replay(spec))
    }

    @Test fun carriesSeedAndIdentityIntoTheSpec() {
        val art = gridOf(listOf("AA", "AA"), mapOf('A' to 1))
        val spec = LevelPlanBuilder.build(art, 123456789L, config.copy(colorCount = 2, levelIndex = 9), "gen-x", 7)
        assertEquals(123456789L, spec.seed)
        assertEquals(9, spec.levelIndex)
        assertEquals("gen-x", spec.generatorId)
        assertEquals(7, spec.generatorVersion)
    }

    private fun checkerboard(size: Int): PixelGrid {
        val rows = (0 until size).map { row ->
            (0 until size).joinToString("") { column -> if ((row + column) % 2 == 0) "A" else "B" }
        }
        return gridOf(rows, mapOf('A' to 1, 'B' to 2))
    }

    private fun gridOf(rows: List<String>, palette: Map<Char, Int>): PixelGrid {
        val width = rows.first().length
        require(rows.all { it.length == width })
        val pixels = rows.flatMap { row -> row.map { ch -> if (ch == '.') null else ColorId(palette.getValue(ch)) } }
        return PixelGrid(width, rows.size, pixels)
    }
}
