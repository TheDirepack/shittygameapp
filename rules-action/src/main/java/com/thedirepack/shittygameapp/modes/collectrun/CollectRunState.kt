package com.thedirepack.shittygameapp.modes.collectrun

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a collect_run level.
 *
 * Everything needed to continue the game is carried here, including the static board description,
 * so restoring a snapshot reproduces the exact future trajectory and no hidden runtime state exists.
 *
 * The default objective wins when every pickup is absorbed. Timed score objectives compare the
 * points from collected pickups to the target before checking the logical-step deadline.
 *
 * Positions are cell-center based doubles. [movePerStep] is the distance advanced per logical step
 * (1.0 cell by default, keeping positions on centers). The body collision radius is fixed in
 * [CollectRunRules.PLAYER_BODY_RADIUS]; the absorb radius grows with the number of absorbed pickups
 * according to [growthThresholds] (see [CollectRunRules.absorbRadius]).
 */
data class CollectRunState(
    val width: Int,
    val height: Int,
    val walls: Set<Cell>,
    val pickups: List<CollectRunPickup>,
    val player: CollectRunPlayer,
    val tick: Long,
    val growthThresholds: List<Int>,
    val baseAbsorbRadius: Double,
    val radiusPerLevel: Double,
    val pickupRadius: Double,
    val movePerStep: Double,
    override val outcome: Outcome = Outcome.RUNNING,
    val objective: CollectRunObjective = CollectRunObjective.CollectAll,
) : ModeState {
    val score: Long get() = pickups.sumOf { if (it.collected) it.points.toLong() else 0L }
    init {
        require(width in 1..MAX_DIMENSION && height in 1..MAX_DIMENSION) { "board dimensions out of bounds" }
        require(walls.all { it.x in 0 until width && it.y in 0 until height }) { "wall outside board bounds" }
        require(growthThresholds.isNotEmpty() && growthThresholds.all { it >= 1 }) { "growth thresholds must be >= 1" }
        require(growthThresholds.zipWithNext().all { (a, b) -> a < b }) { "growth thresholds must be strictly increasing" }
        require(baseAbsorbRadius > 0.0 && radiusPerLevel >= 0.0 && pickupRadius > 0.0) { "radii must be positive" }
        require(movePerStep > 0.0 && movePerStep.isFinite()) { "movePerStep must be positive and finite" }
        require(pickups.map { it.id }.distinct().size == pickups.size) { "pickup ids must be unique" }
        require(pickups.all { it.x in 0.0..width.toDouble() && it.y in 0.0..height.toDouble() }) { "pickup outside board bounds" }
        require(pickups.none { Cell(floorCell(it.x), floorCell(it.y)) in walls }) { "pickup placed on a wall cell" }
        require(player.x in 0.0..width.toDouble() && player.y in 0.0..height.toDouble()) { "player outside board bounds" }
        require(tick >= 0L) { "tick must not be negative" }
    }

    companion object {
        const val MAX_DIMENSION = 64
        const val PLAYER_BODY_RADIUS: Double = 0.35
    }
}
