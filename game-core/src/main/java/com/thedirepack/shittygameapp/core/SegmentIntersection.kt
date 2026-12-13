package com.thedirepack.shittygameapp.core

/** A finite 2D line segment from ([x1], [y1]) to ([x2], [y2]). */
data class LineSegment(
    val x1: Double,
    val y1: Double,
    val x2: Double,
    val y2: Double,
) {
    init {
        require(x1.isFinite() && y1.isFinite() && x2.isFinite() && y2.isFinite()) {
            "segment coordinates must be finite"
        }
    }
}

/** An intersection hit along a swipe segment, with [parameter] in `[0.0, 1.0]`. */
data class SegmentHit<T>(
    val item: T,
    val parameter: Double,
)

/** Deterministic 2D segment intersection and swipe ordering helpers. */
object SegmentIntersections {
    private const val EPSILON = 1e-12

    /**
     * Returns the first parameter `t` in `[0.0, 1.0]` along [swipe] where it intersects
     * [target], or `null` if they do not intersect or if [swipe] has zero length.
     * Endpoint touches and collinear overlaps are treated as intersections.
     */
    fun intersectionParameter(swipe: LineSegment, target: LineSegment): Double? {
        val rx = swipe.x2 - swipe.x1
        val ry = swipe.y2 - swipe.y1
        if (rx == 0.0 && ry == 0.0) return null

        val sx = target.x2 - target.x1
        val sy = target.y2 - target.y1
        val qpx = target.x1 - swipe.x1
        val qpy = target.y1 - swipe.y1

        val rLen = StrictMath.hypot(rx, ry)
        val sLen = StrictMath.hypot(sx, sy)
        val rxs = rx * sy - ry * sx
        val crossScale = maxOf(1.0, rLen * sLen)

        if (StrictMath.abs(rxs) <= EPSILON * crossScale) {
            val qpxr = qpx * ry - qpy * rx
            val colScale = maxOf(1.0, StrictMath.hypot(qpx, qpy) * rLen)
            if (StrictMath.abs(qpxr) > EPSILON * colScale) return null

            val rr = rx * rx + ry * ry
            val t0 = (qpx * rx + qpy * ry) / rr
            val t1 = ((target.x2 - swipe.x1) * rx + (target.y2 - swipe.y1) * ry) / rr
            val lo = minOf(t0, t1)
            val hi = maxOf(t0, t1)
            if (hi < -EPSILON || lo > 1.0 + EPSILON) return null
            return maxOf(0.0, lo).coerceIn(0.0, 1.0)
        }

        val t = (qpx * sy - qpy * sx) / rxs
        val u = (qpx * ry - qpy * rx) / rxs
        if (t < -EPSILON || t > 1.0 + EPSILON || u < -EPSILON || u > 1.0 + EPSILON) {
            return null
        }
        return t.coerceIn(0.0, 1.0)
    }

    /**
     * Returns all targets crossed by [swipe], ordered by increasing intersection
     * parameter along the swipe and then by [tieBreaker].
     */
    fun <T> crossedInOrder(
        swipe: LineSegment,
        targets: List<Pair<T, LineSegment>>,
        tieBreaker: Comparator<T>,
    ): List<SegmentHit<T>> = targets
        .mapNotNull { (item, segment) ->
            intersectionParameter(swipe, segment)?.let { t -> SegmentHit(item, t) }
        }
        .sortedWith(
            compareBy<SegmentHit<T>> { it.parameter }
                .thenComparator { a, b -> tieBreaker.compare(a.item, b.item) },
        )
}
