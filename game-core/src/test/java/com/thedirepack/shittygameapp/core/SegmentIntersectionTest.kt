package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SegmentIntersectionTest {

    @Test
    fun `detects crossing and miss`() {
        val swipe = LineSegment(0.0, 5.0, 10.0, 5.0)
        val hit = LineSegment(4.0, 0.0, 4.0, 10.0)
        val miss = LineSegment(4.0, 6.0, 4.0, 10.0)

        assertEquals(0.4, SegmentIntersections.intersectionParameter(swipe, hit)!!, 1e-9)
        assertNull(SegmentIntersections.intersectionParameter(swipe, miss))
    }

    @Test
    fun `detects endpoint touches and collinear overlaps`() {
        val swipe = LineSegment(0.0, 0.0, 10.0, 0.0)
        val endpointTouch = LineSegment(10.0, 0.0, 10.0, 4.0)
        val collinearInside = LineSegment(3.0, 0.0, 7.0, 0.0)
        val collinearStartsBefore = LineSegment(-2.0, 0.0, 2.0, 0.0)
        val collinearDisjoint = LineSegment(11.0, 0.0, 15.0, 0.0)

        assertEquals(1.0, SegmentIntersections.intersectionParameter(swipe, endpointTouch)!!, 1e-9)
        assertEquals(0.3, SegmentIntersections.intersectionParameter(swipe, collinearInside)!!, 1e-9)
        assertEquals(0.0, SegmentIntersections.intersectionParameter(swipe, collinearStartsBefore)!!, 1e-9)
        assertNull(SegmentIntersections.intersectionParameter(swipe, collinearDisjoint))
    }

    @Test
    fun `parallel non collinear segments do not intersect`() {
        val swipe = LineSegment(0.0, 0.0, 10.0, 0.0)
        val parallel = LineSegment(0.0, 1.0, 10.0, 1.0)
        assertNull(SegmentIntersections.intersectionParameter(swipe, parallel))
    }

    @Test
    fun `orders crossings along swipe direction and breaks ties deterministically`() {
        val targets = listOf(
            "left" to LineSegment(2.0, 0.0, 2.0, 10.0),
            "right" to LineSegment(8.0, 0.0, 8.0, 10.0),
            "mid_b" to LineSegment(5.0, 0.0, 5.0, 10.0),
            "mid_a" to LineSegment(5.0, 2.0, 5.0, 8.0),
        )
        val forward = LineSegment(0.0, 5.0, 10.0, 5.0)
        val reverse = LineSegment(10.0, 5.0, 0.0, 5.0)

        assertEquals(
            listOf("left", "mid_a", "mid_b", "right"),
            SegmentIntersections.crossedInOrder(forward, targets, compareBy { it }).map { it.item },
        )
        assertEquals(
            listOf("right", "mid_a", "mid_b", "left"),
            SegmentIntersections.crossedInOrder(reverse, targets, compareBy { it }).map { it.item },
        )
    }

    @Test
    fun `zero length swipe returns null and non finite coordinates throw`() {
        val zeroSwipe = LineSegment(5.0, 5.0, 5.0, 5.0)
        val target = LineSegment(0.0, 5.0, 10.0, 5.0)
        assertNull(SegmentIntersections.intersectionParameter(zeroSwipe, target))
        assertEquals(emptyList<SegmentHit<String>>(), SegmentIntersections.crossedInOrder(zeroSwipe, listOf("t" to target), compareBy { it }))

        assertThrows(IllegalArgumentException::class.java) { LineSegment(Double.NaN, 0.0, 1.0, 1.0) }
        assertThrows(IllegalArgumentException::class.java) { LineSegment(0.0, Double.POSITIVE_INFINITY, 1.0, 1.0) }
    }
}
