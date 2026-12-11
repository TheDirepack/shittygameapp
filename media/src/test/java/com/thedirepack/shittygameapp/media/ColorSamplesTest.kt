package com.thedirepack.shittygameapp.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorSamplesTest {
    @Test
    fun `transparent pixels map to -1 and opaque pixels to distinct entries`() {
        val image = RasterImage(
            width = 3,
            height = 2,
            pixels = listOf(
                Rgba(0, 0, 0, alpha = 0),
                Rgba(10, 20, 30),
                Rgba(40, 50, 60),
                Rgba(10, 20, 30),
                Rgba(0, 0, 0, alpha = 0),
                Rgba(40, 50, 60),
            ),
        )

        val samples = ColorSamples.of(image)

        assertEquals(listOf(-1, 0, 1, 0, -1, 1), samples.sampleIndex.toList())
        assertEquals(listOf(Rgba(10, 20, 30), Rgba(40, 50, 60)), samples.colors)
        assertEquals(listOf(2L, 2L), samples.counts)
        assertTrue(!samples.isFullyTransparent)
    }

    @Test
    fun `same rgb with different alpha merges into one entry`() {
        val image = RasterImage(
            width = 2,
            height = 1,
            pixels = listOf(Rgba(1, 2, 3, alpha = 200), Rgba(1, 2, 3, alpha = 30)),
        )

        val samples = ColorSamples.of(image)

        assertEquals(1, samples.colors.size)
        assertEquals(Rgba(1, 2, 3), samples.colors[0])
        assertEquals(2L, samples.counts[0])
    }

    @Test
    fun `fully transparent image yields no entries`() {
        val image = RasterImage(2, 2, List(4) { Rgba(9, 9, 9, alpha = 0) })

        val samples = ColorSamples.of(image)

        assertTrue(samples.colors.isEmpty())
        assertTrue(samples.isFullyTransparent)
        assertEquals(listOf(-1, -1, -1, -1), samples.sampleIndex.toList())
    }

    @Test
    fun `entries keep first-occurrence row-major order`() {
        val image = RasterImage(
            width = 4,
            height = 1,
            pixels = listOf(testColor(9), testColor(2), testColor(9), testColor(2)),
        )

        val samples = ColorSamples.of(image)

        assertEquals(listOf(testColor(9), testColor(2)), samples.colors)
    }
}
