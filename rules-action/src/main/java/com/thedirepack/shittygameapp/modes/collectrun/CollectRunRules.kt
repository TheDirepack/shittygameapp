package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.Outcome
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Deterministic geometry, growth and outcome rules for collect_run.
 *
 * Growth: [growthLevel] is 1 + the number of thresholds reached. The total absorb distance is
 * baseAbsorbRadius + (level - 1) * radiusPerLevel + pickupRadius. With the shipped defaults
 * (base 0.35, per level 0.35, pickup 0.3, thresholds [3, 6]) a fresh collector absorbs at 0.65
 * (same cell only), a 3-pickup collector absorbs at exactly 1.0 (orthogonal neighbors too), and a
 * 6-pickup collector absorbs at 1.35. Distance comparisons use squared distances so the 1.0
 * boundary is exact.
 *
 * Collect-all levels win when every pickup is collected. Timed score levels win on reaching the
 * target and otherwise lose at the deadline. A simultaneous win takes precedence.
 */
internal object CollectRunRules {

    /** Fixed body collision radius used against walls and the board boundary. Not affected by growth. */
    const val PLAYER_BODY_RADIUS: Double = CollectRunState.PLAYER_BODY_RADIUS

    fun collectedCount(state: CollectRunState): Int = state.pickups.count { it.collected }

    fun growthLevel(state: CollectRunState): Int = growthLevel(collectedCount(state), state.growthThresholds)

    fun growthLevel(collected: Int, thresholds: List<Int>): Int = 1 + thresholds.count { collected >= it }

    /** Total absorb distance (collector edge to pickup edge included). */
    fun absorbRadius(state: CollectRunState): Double =
        state.baseAbsorbRadius + (growthLevel(state) - 1) * state.radiusPerLevel + state.pickupRadius

    fun absorbRadiusSquared(state: CollectRunState): Double {
        val r = absorbRadius(state)
        return r * r
    }

    fun squaredDistance(ax: Double, ay: Double, bx: Double, by: Double): Double {
        val dx = ax - bx
        val dy = ay - by
        return dx * dx + dy * dy
    }

    fun cellOf(position: Double): Int = floorCell(position)

    fun cellOf(x: Double, y: Double): Cell = Cell(cellOf(x), cellOf(y))

    /** Circle-vs-walls and circle-vs-boundary check for a candidate center position. */
    fun circleHitsBlockedCell(state: CollectRunState, x: Double, y: Double, radius: Double): Boolean {
        if (x - radius < 0.0 || y - radius < 0.0 || x + radius > state.width || y + radius > state.height) {
            return true
        }
        val minX = max(0, floor(x - radius).toInt())
        val maxX = min(state.width - 1, floor(x + radius).toInt())
        val minY = max(0, floor(y - radius).toInt())
        val maxY = min(state.height - 1, floor(y + radius).toInt())
        for (cy in minY..maxY) {
            for (cx in minX..maxX) {
                if (Cell(cx, cy) !in state.walls) continue
                val dx = x - clampToAxis(x, cx.toDouble(), (cx + 1).toDouble())
                val dy = y - clampToAxis(y, cy.toDouble(), (cy + 1).toDouble())
                if (dx * dx + dy * dy <= radius * radius) return true
            }
        }
        return false
    }

    /**
     * Swept circle-vs-wall check for a cardinal move, plus the destination boundary check.
     * For each wall, the perpendicular distance determines the exact horizontal or vertical
     * reach of the circle; intersecting that expanded interval anywhere along the center path
     * blocks the whole move. This prevents tunnelling without approximating curved corners.
     */
    fun circlePathHitsBlockedCell(
        state: CollectRunState,
        fromX: Double,
        fromY: Double,
        toX: Double,
        toY: Double,
        radius: Double,
    ): Boolean {
        if (circleHitsBlockedCell(state, toX, toY, radius)) return true
        if (fromX == toX && fromY == toY) return false
        require(fromX == toX || fromY == toY) { "collect_run movement must be cardinal" }

        val radiusSquared = radius * radius
        for (wall in state.walls) {
            if (fromY == toY) {
                val dy = fromY - clampToAxis(fromY, wall.y.toDouble(), (wall.y + 1).toDouble())
                val remaining = radiusSquared - dy * dy
                if (remaining < 0.0) continue
                val reach = sqrt(remaining)
                val minCenterX = min(fromX, toX)
                val maxCenterX = max(fromX, toX)
                if (maxCenterX >= wall.x - reach && minCenterX <= wall.x + 1 + reach) return true
            } else {
                val dx = fromX - clampToAxis(fromX, wall.x.toDouble(), (wall.x + 1).toDouble())
                val remaining = radiusSquared - dx * dx
                if (remaining < 0.0) continue
                val reach = sqrt(remaining)
                val minCenterY = min(fromY, toY)
                val maxCenterY = max(fromY, toY)
                if (maxCenterY >= wall.y - reach && minCenterY <= wall.y + 1 + reach) return true
            }
        }
        return false
    }

    private fun clampToAxis(v: Double, lo: Double, hi: Double): Double = if (v < lo) lo else if (v > hi) hi else v

    /** Absorb every eligible pickup within radius, in stable list order, and report what was absorbed. */
    fun collectInRange(state: CollectRunState): Pair<List<CollectRunPickup>, List<CollectRunChange.PickupCollected>> {
        val remaining = ArrayList<CollectRunPickup>(state.pickups.size)
        val collectedEvents = ArrayList<CollectRunChange.PickupCollected>()
        var collectedSoFar = state.pickups.count { it.collected }
        val startLevel = growthLevel(collectedSoFar, state.growthThresholds)
        val radiusSquared = absorbRadiusSquared(state)
        for (pickup in state.pickups) {
            if (pickup.collected || startLevel < pickup.requiredLevel) {
                remaining += pickup
                continue
            }
            val d2 = squaredDistance(state.player.x, state.player.y, pickup.x, pickup.y)
            if (d2 <= radiusSquared) {
                collectedSoFar += 1
                val level = growthLevel(collectedSoFar, state.growthThresholds)
                remaining += pickup.copy(collected = true)
                collectedEvents += CollectRunChange.PickupCollected(pickup.id, pickup.x, pickup.y, collectedSoFar, level)
            } else {
                remaining += pickup
            }
        }
        return remaining to collectedEvents
    }

    fun evaluate(state: CollectRunState): Outcome = when (val objective = state.objective) {
        CollectRunObjective.CollectAll -> if (state.pickups.all { it.collected }) Outcome.WON else Outcome.RUNNING
        is CollectRunObjective.TimedScore -> when {
            state.score >= objective.target -> Outcome.WON
            state.tick >= objective.timeLimitTicks -> Outcome.LOST
            else -> Outcome.RUNNING
        }
    }
}
