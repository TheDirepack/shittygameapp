package com.thedirepack.shittygameapp.core

/** A point and its velocity, expressed in the caller's fixed-point units. */
data class MovingPoint(val x: Long, val y: Long, val vx: Long, val vy: Long)

/** A maximum distance from a fixed anchor, in the same units as [MovingPoint]. */
data class DistanceConstraint(val x: Long, val y: Long, val maxDistance: Long) {
    init {
        require(maxDistance >= 0) { "maxDistance must be non-negative" }
    }
}

/** Projects an attempted position onto each tether and removes outward velocity. */
object DistanceConstraints {
    fun distance(x: Long, y: Long, anchorX: Long, anchorY: Long): Long =
        StrictMath.ceil(StrictMath.hypot(x.toDouble() - anchorX, y.toDouble() - anchorY)).toLong()

    /** Stable constraint order and bounded iterations keep multi-tether results reproducible. */
    fun resolve(point: MovingPoint, constraints: List<DistanceConstraint>): MovingPoint {
        var result = point
        repeat(8) {
            for (constraint in constraints) {
                val dx = result.x.toDouble() - constraint.x
                val dy = result.y.toDouble() - constraint.y
                val distance = StrictMath.hypot(dx, dy)
                if (distance <= constraint.maxDistance || distance == 0.0) continue
                val nx = dx / distance
                val ny = dy / distance
                val outward = (result.vx * nx + result.vy * ny).coerceAtLeast(0.0)
                result = MovingPoint(
                    x = (constraint.x + nx * constraint.maxDistance).toLong(),
                    y = (constraint.y + ny * constraint.maxDistance).toLong(),
                    vx = (result.vx - outward * nx).toLong(),
                    vy = (result.vy - outward * ny).toLong(),
                )
            }
        }
        return result
    }
}
