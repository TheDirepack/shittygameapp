package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AntArtPlannerStressTest {

    @Test
    fun denseRandomArtAlwaysPlansToACompleteOrder() {
        val rng = Random(31337L)
        for (width in intArrayOf(3, 4, 5, 7, 9, 12, 16)) {
            for (height in intArrayOf(3, 4, 5, 7, 9, 12, 16)) {
                for (colorCount in intArrayOf(2, 3)) {
                    for (fillRate in intArrayOf(85, 90, 95, 100)) {
                        for (symmetric in booleanArrayOf(false, true)) {
                            for (round in 0 until 6) {
                                val art = denseArt(rng, width, height, colorCount, fillRate, symmetric)
                                val config = GenerationConfig(width = width, height = height, colorCount = colorCount, maxQuota = 1, activeSlots = 1)
                                val spec = LevelPlanBuilder.build(art, rng.nextLong(), config, "stress", 1, horizontallySymmetric = symmetric)
                                assertEquals("planning failed for $width x $height colors=$colorCount fill=$fillRate symmetric=$symmetric", Outcome.WON, GenerationTestSupport.replay(spec))
                                GenerationTestSupport.assertLegalSpec(spec, config, "stress", 1)
                                GenerationTestSupport.assertNontrivialArt(spec)
                                if (symmetric) GenerationTestSupport.assertHorizontallySymmetric(spec.fullArt)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun adversarialLatticesPlanWithinTheRepairCap() {
        val lattices = listOf<(Int, Int) -> PixelGrid>(
            { w, h -> checkerboard(w, h) },
            { w, h -> rings(w, h) },
            { w, h -> spiral(w, h) },
            { w, h -> stripes(w, h) },
            { w, h -> comb(w, h) },
        )
        for (lattice in lattices) {
            for (width in intArrayOf(3, 5, 8, 11, 16)) {
                for (height in intArrayOf(3, 5, 8, 11, 16)) {
                    for (colorCount in intArrayOf(2, 3)) {
                        for (symmetric in booleanArrayOf(false, true)) {
                            val art = if (symmetric) mirror(lattice(width, height)) else lattice(width, height)
                            val used = art.pixels.filterNotNull().maxOf { it.value }
                            if (used > colorCount) continue
                            val config = GenerationConfig(width = width, height = height, colorCount = colorCount, maxQuota = 2, activeSlots = 1)
                            val spec = LevelPlanBuilder.build(art, 99L, config, "stress", 1, horizontallySymmetric = symmetric)
                            assertEquals("lattice=$width x$height colors=$colorCount symmetric=$symmetric", Outcome.WON, GenerationTestSupport.replay(spec))
                            GenerationTestSupport.assertLegalSpec(spec, config, "stress", 1)
                            if (symmetric) GenerationTestSupport.assertHorizontallySymmetric(spec.fullArt)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun repairsOnlyRecolorAndNeverChangePixelMass() {
        val rng = Random(9090L)
        for (round in 0 until 3000) {
            val width = 3 + rng.nextInt(14)
            val height = 3 + rng.nextInt(14)
            val colorCount = 2 + rng.nextInt(5)
            val art = denseArt(rng, width, height, colorCount, 80 + rng.nextInt(21), rng.nextBoolean())
            val massBefore = art.pixels.count { it != null }
            val config = GenerationConfig(width = width, height = height, colorCount = colorCount, maxQuota = 1 + rng.nextInt(8), activeSlots = 1 + rng.nextInt(8))
            val spec = LevelPlanBuilder.build(art, rng.nextLong(), config, "stress", 1)
            assertEquals("mass must be conserved by planning for $width x $height", massBefore, spec.fullArt.pixels.count { it != null })
            assertEquals("replay must win", Outcome.WON, GenerationTestSupport.replay(spec))
        }
    }

    private fun denseArt(rng: Random, width: Int, height: Int, colorCount: Int, fillRate: Int, symmetric: Boolean): PixelGrid {
        val generatedColumns = if (symmetric) (width + 1) / 2 else width
        val pixels = MutableList<ColorId?>(width * height) { null }
        for (row in 0 until height) {
            for (column in 0 until generatedColumns) {
                if (rng.nextInt(100) >= fillRate) continue
                val color = ColorId(1 + rng.nextInt(colorCount))
                pixels[row * width + column] = color
                if (symmetric) pixels[row * width + (width - 1 - column)] = color
            }
        }
        // Holes are topped up in mirror pairs so symmetric input stays symmetric.
        for (row in 0 until height) {
            for (column in 0 until generatedColumns) {
                val index = row * width + column
                if (pixels[index] != null) continue
                val color = ColorId(1 + rng.nextInt(colorCount))
                pixels[index] = color
                if (symmetric) pixels[row * width + (width - 1 - column)] = color
            }
        }
        return PixelGrid(width, height, pixels.toList())
    }

    /** Mirrors the generated half of [art] onto its right half so the fixture is truly symmetric. */
    private fun mirror(art: PixelGrid): PixelGrid {
        val generated = (art.width + 1) / 2
        val pixels = art.pixels.toMutableList()
        for (row in 0 until art.height) {
            for (column in 0 until generated) {
                pixels[row * art.width + (art.width - 1 - column)] = pixels[row * art.width + column]
            }
        }
        return PixelGrid(art.width, art.height, pixels.toList())
    }

    private fun checkerboard(width: Int, height: Int): PixelGrid {
        val pixels = (0 until width * height).map { ColorId(1 + (it / width + it % width) % 2) }
        return PixelGrid(width, height, pixels)
    }

    private fun stripes(width: Int, height: Int): PixelGrid {
        val pixels = (0 until width * height).map { index -> ColorId(1 + index % width / 3) }
        return PixelGrid(width, height, pixels)
    }

    private fun rings(width: Int, height: Int): PixelGrid {
        val pixels = (0 until width * height).map { index ->
            val row = index / width
            val column = index % width
            val ring = minOf(row, height - 1 - row, column, width - 1 - column)
            ColorId(1 + ring % 3)
        }
        return PixelGrid(width, height, pixels)
    }

    private fun spiral(width: Int, height: Int): PixelGrid {
        val pixels = MutableList(width * height) { ColorId(1 + (it / width + it % width) % 3) }
        return PixelGrid(width, height, pixels)
    }

    private fun comb(width: Int, height: Int): PixelGrid {
        val pixels = (0 until width * height).map { index ->
            val row = index / width
            val column = index % width
            if (row % 2 == 0 || column % 4 == 0) ColorId(1 + column % 3) else ColorId(3)
        }
        return PixelGrid(width, height, pixels)
    }
}