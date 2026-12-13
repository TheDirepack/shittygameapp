package com.thedirepack.shittygameapp.mechanics

/** A deterministic axis-swept move. The caller owns collision and board policy. */
object VectorMotion {
    data class Result(val x: Double, val y: Double, val blockedX: Boolean, val blockedY: Boolean)

    /** Resolve horizontal movement first, then vertical movement from the resulting position. */
    fun move(
        x: Double,
        y: Double,
        deltaX: Double,
        deltaY: Double,
        isBlocked: (fromX: Double, fromY: Double, toX: Double, toY: Double) -> Boolean,
    ): Result {
        require(x.isFinite() && y.isFinite() && deltaX.isFinite() && deltaY.isFinite())
        val targetX = x + deltaX
        val targetY = y + deltaY
        require(targetX.isFinite() && targetY.isFinite())
        val blockedX = deltaX != 0.0 && isBlocked(x, y, targetX, y)
        val nextX = if (blockedX) x else targetX
        val blockedY = deltaY != 0.0 && isBlocked(nextX, y, nextX, targetY)
        return Result(nextX, if (blockedY) y else targetY, blockedX, blockedY)
    }
}
