package com.thedirepack.shittygameapp.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 100 synthetic images (4 sizes x 5 palettes x 5 seeds), each quantized under two
 * color counts (half and exact distinct) by two fresh quantizer instances. Every
 * scenario asserts repeatable output plus contract invariants.
 */
class KMeansMediaQuantizerDeterminismTest {
    private val sizes = listOf(7 to 5, 16 to 16, 23 to 11, 64 to 9)
    private val paletteSizes = listOf(1, 3, 8, 17, 40)
    private val seeds = listOf(0L, 1L, 42L, 123L, -7L)

    @Test
    fun `size 7x5 matrix is deterministic and valid`() = runMatrix(7, 5)

    @Test
    fun `size 16x16 matrix is deterministic and valid`() = runMatrix(16, 16)

    @Test
    fun `size 23x11 matrix is deterministic and valid`() = runMatrix(23, 11)

    @Test
    fun `size 64x9 matrix is deterministic and valid`() = runMatrix(64, 9)

    @Test
    fun `solid images produce identical output across seeds`() {
        val source = solidImage(9, 6, testColor(3))
        val reference = KMeansMediaQuantizer(seeds[0]).quantize(source, 4)
        for (seed in seeds.drop(1)) {
            assertEquals(reference, KMeansMediaQuantizer(seed).quantize(source, 4))
        }
    }

    @Test
    fun `scenario count reaches at least one hundred`() {
        val scenarios = sizes.size * paletteSizes.size * seeds.size * 2
        assertTrue("expected at least 100 scenarios, had $scenarios", scenarios >= 100)
    }

    private fun runMatrix(width: Int, height: Int) {
        var scenarios = 0
        for (paletteSize in paletteSizes) {
            for (seed in seeds) {
                val source = syntheticImage(width, height, paletteSize, seed, transparentStride = 11)
                val distinct = opaqueDistinctCount(source)
                for (colorCount in listOf(((paletteSize + 1) / 2).coerceAtLeast(1), paletteSize)) {
                    val first = KMeansMediaQuantizer(seed).quantize(source, colorCount)
                    val second = KMeansMediaQuantizer(seed).quantize(source, colorCount)
                    assertEquals(
                        "scenario $scenarios (seed=$seed, palette=$paletteSize, k=$colorCount)",
                        first,
                        second,
                    )
                    assertInvariants(first, source, colorCount, distinct, scenarios)
                    scenarios++
                }
            }
        }
        assertTrue("matrix must run 50 scenarios, ran $scenarios", scenarios == 50)
    }

    private fun assertInvariants(
        result: QuantizedImage,
        source: RasterImage,
        colorCount: Int,
        distinct: Int,
        scenario: Int,
    ) {
        assertEquals(source.width, result.width)
        assertEquals(source.height, result.height)
        assertTrue("scenario $scenario: palette must not be empty", result.palette.isNotEmpty())
        assertTrue(
            "scenario $scenario: palette ${result.palette.size} exceeds colorCount $colorCount",
            result.palette.size <= colorCount,
        )
        assertTrue(
            "scenario $scenario: palette exceeds distinct source colors $distinct",
            result.palette.size <= distinct,
        )
        for (position in source.pixels.indices) {
            val id = result.pixels[position]
            if (source.pixels[position].isTransparent) {
                assertNull("scenario $scenario: position $position must be null", id)
                continue
            }
            check(id != null) { "scenario $scenario: opaque pixel $position lost" }
            check(id.value in 1..result.palette.size) {
                "scenario $scenario: id ${id.value} outside palette"
            }
            val assigned = result.palette[id.value - 1]
            val distance = rgbSquaredDistance(source.pixels[position], assigned)
            val best = result.palette.minOf { rgbSquaredDistance(source.pixels[position], it) }
            check(distance == best) {
                "scenario $scenario: pixel $position not mapped to a nearest palette color"
            }
        }
    }
}
