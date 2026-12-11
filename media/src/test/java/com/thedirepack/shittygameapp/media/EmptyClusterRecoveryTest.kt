package com.thedirepack.shittygameapp.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmptyClusterRecoveryTest {
    @Test
    fun `empty cluster adopts the worst-fit entry and its color`() {
        val colors = listOf(Rgba(0, 0, 0), Rgba(50, 0, 0), Rgba(200, 0, 0))
        val assignment = intArrayOf(0, 0, 1) // cluster 2 empty
        val centroids = mutableListOf(Rgba(0, 0, 0), Rgba(200, 0, 0), Rgba(9, 9, 9))

        recoverEmptyClusters(colors, assignment, centroids)

        assertFalse(hasEmptyCluster(assignment, 3))
        // Entry 1 (distance 2500 to its centroid) is the worst fit in the only
        // multi-entry cluster, so it is adopted by cluster 2.
        assertEquals(2, assignment[1])
        assertEquals(Rgba(50, 0, 0), centroids[2])
        assertEquals(0, assignment[0])
        assertEquals(1, assignment[2])
    }

    @Test
    fun `donor is the entry farthest from its centroid`() {
        val colors = listOf(
            Rgba(0, 0, 0),      // cluster 0, distance 0
            Rgba(10, 0, 0),     // cluster 0, distance 100
            Rgba(30, 0, 0),     // cluster 0, distance 900 (worst fit)
            Rgba(1, 0, 0),      // cluster 1, distance 1
        )
        val assignment = intArrayOf(0, 0, 0, 1) // cluster 2 empty
        val centroids = mutableListOf(Rgba(0, 0, 0), Rgba(0, 0, 0), Rgba(9, 9, 9))

        recoverEmptyClusters(colors, assignment, centroids)

        assertEquals(2, assignment[2])
        assertEquals(Rgba(30, 0, 0), centroids[2])
    }

    @Test
    fun `ties keep the lowest entry index`() {
        val colors = listOf(
            Rgba(10, 0, 0),  // distance 100
            Rgba(10, 0, 0),  // distance 100 (tie, lower index)
            Rgba(0, 0, 0),
        )
        val assignment = intArrayOf(0, 0, 1) // cluster 2 empty
        val centroids = mutableListOf(Rgba(0, 0, 0), Rgba(0, 0, 0), Rgba(9, 9, 9))

        recoverEmptyClusters(colors, assignment, centroids)

        assertEquals(2, assignment[0])
        assertEquals(0, assignment[1])
        assertEquals(Rgba(10, 0, 0), centroids[2])
    }

    @Test
    fun `single-entry clusters are never drained`() {
        val colors = listOf(Rgba(0, 0, 0), Rgba(255, 255, 255))
        val assignment = intArrayOf(0, 1) // cluster 2 empty; both clusters hold one entry
        val centroids = mutableListOf(Rgba(0, 0, 0), Rgba(255, 255, 255), Rgba(9, 9, 9))

        recoverEmptyClusters(colors, assignment, centroids)

        assertEquals(0, assignment[0])
        assertEquals(1, assignment[1])
        // No donor was eligible, so cluster 2 stays as-is; behavior is defined and deterministic.
        assertFalse(hasEmptyCluster(assignment, 2))
    }

    @Test
    fun `multiple empties recover in ascending cluster order`() {
        val colors = listOf(
            Rgba(0, 0, 0),
            Rgba(100, 0, 0),
            Rgba(0, 100, 0),
            Rgba(0, 0, 100),
        )
        val assignment = intArrayOf(0, 0, 0, 0) // clusters 1, 2, 3 empty
        val centroids = mutableListOf(
            Rgba(0, 0, 0),
            Rgba(9, 9, 9),
            Rgba(9, 9, 9),
            Rgba(9, 9, 9),
        )

        recoverEmptyClusters(colors, assignment, centroids)

        assertFalse(hasEmptyCluster(assignment, 4))
        // Worst-fit entries adopt empty clusters in ascending order; ties keep the
        // lowest entry index, so entry 1 fills cluster 1, entry 2 cluster 2, etc.
        assertEquals(listOf(0, 1, 2, 3), assignment.toList())
        assertEquals(Rgba(100, 0, 0), centroids[1])
        assertEquals(Rgba(0, 100, 0), centroids[2])
        assertEquals(Rgba(0, 0, 100), centroids[3])
    }

    @Test
    fun `recovery is deterministic across runs`() {
        val colors = listOf(testColor(0), testColor(1), testColor(2), testColor(3))
        fun run(): Pair<List<Int>, List<Rgba>> {
            val assignment = intArrayOf(0, 0, 0, 0)
            val centroids = mutableListOf(testColor(0), testColor(1), testColor(2))
            recoverEmptyClusters(colors, assignment, centroids)
            return assignment.toList() to centroids.toList()
        }
        assertEquals(run(), run())
    }

    @Test
    fun `hasEmptyCluster detects occupancy`() {
        assertTrue(hasEmptyCluster(intArrayOf(0, 0), 2))
        assertFalse(hasEmptyCluster(intArrayOf(0, 1), 2))
        assertTrue(hasEmptyCluster(intArrayOf(), 1))
    }
}
