package com.thedirepack.shittygameapp.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CentroidInitializerTest {
    private val colors = listOf(testColor(0), testColor(5), testColor(9), testColor(40), testColor(88))
    private val counts = listOf(10L, 1L, 7L, 3L, 1L)

    @Test
    fun `returns exactly clusterCount distinct colors from the input`() {
        val centroids = initializeCentroids(colors, counts, clusterCount = 3, rng = SeededRng(4L))

        assertEquals(3, centroids.size)
        assertEquals(3, centroids.toSet().size)
        assertTrue(centroids.all { it in colors })
    }

    @Test
    fun `full cluster count returns every color exactly once`() {
        val centroids = initializeCentroids(colors, counts, clusterCount = colors.size, rng = SeededRng(2L))

        assertEquals(colors.toSet(), centroids.toSet())
        assertEquals(colors.size, centroids.size)
    }

    @Test
    fun `same seed produces the same initialization`() {
        val first = initializeCentroids(colors, counts, clusterCount = 4, rng = SeededRng(17L))
        val second = initializeCentroids(colors, counts, clusterCount = 4, rng = SeededRng(17L))

        assertEquals(first, second)
    }

    @Test
    fun `different seeds stay valid`() {
        for (seed in listOf(0L, 1L, -3L, 999L)) {
            val centroids = initializeCentroids(colors, counts, clusterCount = 3, rng = SeededRng(seed))
            assertEquals(3, centroids.size)
            assertTrue(centroids.all { it in colors })
        }
    }

    @Test
    fun `single color input yields that color`() {
        val centroids = initializeCentroids(listOf(testColor(2)), listOf(5L), clusterCount = 1, rng = SeededRng(0L))

        assertEquals(listOf(testColor(2)), centroids)
    }

    @Test
    fun `out of range cluster count is rejected`() {
        for (clusterCount in listOf(0, colors.size + 1)) {
            try {
                initializeCentroids(colors, counts, clusterCount, rng = SeededRng(1L))
                throw AssertionError("clusterCount=$clusterCount must be rejected")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }
    }
}
