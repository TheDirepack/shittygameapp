package com.thedirepack.shittygameapp.media

import org.junit.Assert.assertEquals
import org.junit.Test

class CentroidUpdaterTest {
    @Test
    fun `weighted means round half up per channel`() {
        val colors = listOf(Rgba(0, 0, 0), Rgba(10, 20, 30))
        val counts = listOf(1L, 3L)
        val assignment = intArrayOf(0, 0)
        val previous = listOf(Rgba(0, 0, 0))

        val means = computeClusterMeans(colors, counts, assignment, previous)

        // red: 30/4 = 7.5 -> 8, green: 60/4 = 15, blue: 90/4 = 22.5 -> 23
        assertEquals(listOf(Rgba(8, 15, 23)), means)
    }

    @Test
    fun `separate clusters get separate means`() {
        val colors = listOf(Rgba(0, 0, 0), Rgba(100, 100, 100), Rgba(10, 10, 10), Rgba(20, 20, 20))
        val counts = listOf(1L, 1L, 1L, 1L)
        val assignment = intArrayOf(0, 1, 0, 0)
        val previous = listOf(Rgba(0, 0, 0), Rgba(0, 0, 0))

        val means = computeClusterMeans(colors, counts, assignment, previous)

        assertEquals(listOf(Rgba(10, 10, 10), Rgba(100, 100, 100)), means)
    }

    @Test
    fun `empty cluster keeps its previous centroid`() {
        val colors = listOf(Rgba(4, 4, 4))
        val counts = listOf(2L)
        val assignment = intArrayOf(1)
        val previous = listOf(Rgba(9, 9, 9), Rgba(8, 8, 8))

        val means = computeClusterMeans(colors, counts, assignment, previous)

        assertEquals(listOf(Rgba(9, 9, 9), Rgba(4, 4, 4)), means)
    }

    @Test
    fun `exact means are preserved without rounding error`() {
        val colors = listOf(Rgba(3, 6, 9), Rgba(4, 8, 12))
        val counts = listOf(1L, 1L)
        val assignment = intArrayOf(0, 0)
        val previous = listOf(Rgba(0, 0, 0))

        val means = computeClusterMeans(colors, counts, assignment, previous)

        // red 3.5 -> 4, green 7, blue 10.5 -> 11 (half up)
        assertEquals(listOf(Rgba(4, 7, 11)), means)
    }

    @Test
    fun `rounding boundary cases are deterministic`() {
        fun meanOf(vararg channels: Int): Int {
            val colors = channels.map { Rgba(it, 0, 0) }
            val counts = List(channels.size) { 1L }
            val assignment = IntArray(channels.size)
            return computeClusterMeans(colors, counts, assignment, listOf(Rgba(0, 0, 0)))[0].red
        }
        // 5/2 = 2.5 -> 3; 4/2 = 2; 7/3 -> 2; 8/3 -> 3
        assertEquals(3, meanOf(2, 3))
        assertEquals(2, meanOf(2, 2))
        assertEquals(2, meanOf(2, 2, 3))
        assertEquals(3, meanOf(2, 3, 3))
    }
}
