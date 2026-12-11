package com.thedirepack.shittygameapp.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KMeansMediaQuantizerTest {
    private val quantizer = KMeansMediaQuantizer(seed = 0)

    @Test
    fun `quantizer exposes the kmeans id`() {
        assertEquals("kmeans", quantizer.id)
    }

    @Test
    fun `solid image collapses to a single exact palette entry`() {
        val source = solidImage(8, 8, Rgba(12, 200, 90))

        val result = quantizer.quantize(source, colorCount = 5)

        assertEquals(1, result.palette.size)
        assertEquals(Rgba(12, 200, 90), result.palette[0])
        assertEquals(List(64) { com.thedirepack.shittygameapp.core.ColorId(1) }, result.pixels)
    }

    @Test
    fun `fully transparent image returns one transparent entry and only nulls`() {
        val source = syntheticImage(6, 4, distinctColors = 3, seed = 5, transparentStride = 1)

        val result = quantizer.quantize(source, colorCount = 4)

        assertEquals(listOf(Rgba(0, 0, 0, alpha = 0)), result.palette)
        assertEquals(List(24) { null }, result.pixels)
        val grid = result.toPixelGrid()
        assertEquals(6, grid.width)
        assertEquals(4, grid.height)
        assertTrue(grid.isEmpty())
    }

    @Test
    fun `transparency is preserved positionally and semi-alpha pixels stay opaque`() {
        val source = RasterImage(
            width = 3,
            height = 2,
            pixels = listOf(
                Rgba(1, 2, 3, alpha = 0),
                Rgba(10, 20, 30, alpha = 128),
                Rgba(40, 50, 60),
                Rgba(70, 80, 90, alpha = 1),
                Rgba(1, 2, 3, alpha = 0),
                Rgba(100, 110, 120, alpha = 255),
            ),
        )

        val result = quantizer.quantize(source, colorCount = 4)

        assertNull(result.pixels[0])
        assertNull(result.pixels[4])
        for (position in listOf(1, 2, 3, 5)) {
            assertTrue("pixel $position must be opaque", result.pixels[position] != null)
        }
        result.palette.forEach { assertEquals(255, it.alpha) }
    }

    @Test
    fun `same rgb with different alpha quantizes to one entry`() {
        val source = RasterImage(
            width = 2,
            height = 1,
            pixels = listOf(Rgba(10, 20, 30, alpha = 255), Rgba(10, 20, 30, alpha = 64)),
        )

        val result = quantizer.quantize(source, colorCount = 2)

        assertEquals(1, result.palette.size)
        assertEquals(Rgba(10, 20, 30), result.palette[0])
        assertEquals(1, result.pixels[0]?.value)
        assertEquals(1, result.pixels[1]?.value)
    }

    @Test
    fun `fewer source pixels than requested colors caps the palette`() {
        val source = RasterImage(
            width = 3,
            height = 1,
            pixels = listOf(testColor(0), testColor(1), testColor(2)),
        )

        val result = quantizer.quantize(source, colorCount = 100)

        assertEquals(3, result.palette.size)
        for (position in 0..2) {
            val id = result.pixels[position]!!.value
            assertEquals(testColor(position), result.palette[id - 1])
        }
    }

    @Test
    fun `duplicate colors cap the palette at distinct count and stay deterministic`() {
        val source = RasterImage(
            width = 4,
            height = 4,
            pixels = List(16) { testColor(it % 3) },
        )

        val first = quantizer.quantize(source, colorCount = 10)
        val second = KMeansMediaQuantizer(seed = 0).quantize(source, colorCount = 10)

        assertEquals(3, first.palette.size)
        assertEquals(first, second)
    }

    @Test
    fun `exact palette and index mapping when color count matches distinct colors`() {
        val colors = listOf(testColor(0), testColor(9), testColor(17), testColor(40), testColor(88))
        val layout = listOf(0, 1, 2, 3, 4, 4, 3, 2, 1, 0, 2, 2, 2, 2, 2, 0, 0, 1, 1, 1)
        val source = RasterImage(
            width = 5,
            height = 4,
            pixels = layout.map { colors[it] },
        )
        // 5x4 = 20 pixels, every source color used.

        val result = quantizer.quantize(source, colorCount = 5)

        assertEquals(colors.toSet(), result.palette.toSet())
        val usedIds = mutableSetOf<Int>()
        for (position in layout.indices) {
            val id = result.pixels[position]!!.value
            usedIds += id
            assertEquals("pixel $position maps to its exact source color", colors[layout[position]], result.palette[id - 1])
        }
        assertEquals((1..5).toSet(), usedIds)
    }

    @Test
    fun `pixel maps to a nearest palette color on assorted images`() {
        val sources = listOf(
            syntheticImage(9, 7, distinctColors = 6, seed = 11),
            syntheticImage(12, 5, distinctColors = 9, seed = 12, transparentStride = 7),
            syntheticImage(20, 20, distinctColors = 24, seed = 13),
            syntheticImage(5, 30, distinctColors = 12, seed = 14, transparentStride = 4),
        )
        val colorCounts = listOf(2, 5, 8, 16)

        for (source in sources) {
            for (colorCount in colorCounts) {
                assertNearestMapping(quantizer.quantize(source, colorCount), source)
            }
        }
    }

    @Test
    fun `single pixel image quantizes exactly`() {
        val source = RasterImage(1, 1, listOf(Rgba(250, 1, 130)))

        val result = quantizer.quantize(source, colorCount = 1)

        assertEquals(listOf(Rgba(250, 1, 130)), result.palette)
        assertEquals(listOf(com.thedirepack.shittygameapp.core.ColorId(1)), result.pixels)
    }

    @Test
    fun `max color count value is accepted`() {
        val source = syntheticImage(4, 4, distinctColors = 5, seed = 3)

        val result = quantizer.quantize(source, Int.MAX_VALUE)

        assertTrue(result.palette.size in 1..5)
        assertNearestMapping(result, source)
    }

    @Test
    fun `non-positive color count is rejected`() {
        val source = solidImage(2, 2, Rgba(1, 2, 3))
        for (colorCount in listOf(0, -1, -100)) {
            try {
                quantizer.quantize(source, colorCount)
                throw AssertionError("colorCount=$colorCount must be rejected")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test
    fun `quantize is repeatable on the same instance`() {
        val source = syntheticImage(11, 13, distinctColors = 10, seed = 21, transparentStride = 5)

        val first = quantizer.quantize(source, 7)
        val second = quantizer.quantize(source, 7)

        assertEquals(first, second)
    }

    @Test
    fun `toPixelGrid preserves dimensions and transparency`() {
        val source = syntheticImage(7, 5, distinctColors = 4, seed = 33, transparentStride = 3)

        val grid = quantizer.quantize(source, 3).toPixelGrid()

        assertEquals(7, grid.width)
        assertEquals(5, grid.height)
        for (position in source.pixels.indices) {
            val row = position / 7
            val column = position % 7
            val gridValue = grid.get(com.thedirepack.shittygameapp.core.GridPosition(row, column))
            if (source.pixels[position].isTransparent) {
                assertNull("position $position", gridValue)
            } else {
                assertTrue("position $position", gridValue != null && gridValue.value in 1..3)
            }
        }
    }

    @Test
    fun `large bounded workload completes deterministically`() {
        val source = syntheticImage(128, 128, distinctColors = 200, seed = 77)

        val first = quantizer.quantize(source, 64)
        val second = KMeansMediaQuantizer(seed = 0).quantize(source, 64)

        assertEquals(first, second)
        assertTrue(first.palette.size in 1..64)
        assertNearestMapping(first, source)
    }

    private fun assertNearestMapping(result: QuantizedImage, source: RasterImage) {
        for (position in source.pixels.indices) {
            val id = result.pixels[position]
            if (source.pixels[position].isTransparent) {
                assertNull("position $position must stay transparent", id)
                continue
            }
            check(id != null) { "opaque pixel $position must map to a color" }
            val assigned = result.palette[id.value - 1]
            val distance = rgbSquaredDistance(source.pixels[position], assigned)
            val best = result.palette.minOf { rgbSquaredDistance(source.pixels[position], it) }
            check(distance == best) {
                "pixel $position assigned distance $distance but nearest palette distance is $best"
            }
        }
    }
}
