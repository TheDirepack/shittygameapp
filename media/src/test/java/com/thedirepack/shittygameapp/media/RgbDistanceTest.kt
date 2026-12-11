package com.thedirepack.shittygameapp.media

import org.junit.Assert.assertEquals
import org.junit.Test

class RgbDistanceTest {
    @Test
    fun `identical colors are zero distance`() {
        assertEquals(0, rgbSquaredDistance(Rgba(1, 2, 3), Rgba(1, 2, 3)))
    }

    @Test
    fun `distance ignores alpha`() {
        assertEquals(
            0,
            rgbSquaredDistance(Rgba(5, 5, 5, alpha = 0), Rgba(5, 5, 5, alpha = 255)),
        )
    }

    @Test
    fun `distance is symmetric`() {
        val a = Rgba(12, 250, 3)
        val b = Rgba(200, 1, 99)
        assertEquals(rgbSquaredDistance(a, b), rgbSquaredDistance(b, a))
    }

    @Test
    fun `known distances match expected values`() {
        assertEquals(25, rgbSquaredDistance(Rgba(0, 0, 0), Rgba(3, 4, 0)))
        assertEquals(65025, rgbSquaredDistance(Rgba(0, 0, 0), Rgba(255, 0, 0)))
        assertEquals(195075, rgbSquaredDistance(Rgba(0, 0, 0), Rgba(255, 255, 255)))
        assertEquals(1, rgbSquaredDistance(Rgba(255, 255, 255), Rgba(254, 255, 255)))
    }
}
