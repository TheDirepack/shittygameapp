package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/** Stable rejection codes surfaced through [com.thedirepack.shittygameapp.core.GameActionResult]. */
object ShapeBoardRejections {
    const val GAME_FINISHED = "GAME_FINISHED"
    const val UNKNOWN_OFFER = "UNKNOWN_OFFER"
    const val INVALID_ROTATION = "INVALID_ROTATION"
    const val OUT_OF_BOUNDS = "OUT_OF_BOUNDS"
    const val CELL_OCCUPIED = "CELL_OCCUPIED"
}

/**
 * Square shape_board grid: [size] x [size] cells with [occupied] holding every filled cell.
 *
 * INTEGRATION SEAM (docs/MECHANICS_API.md): this is the mode-local board model, kept
 * deliberately compatible with mechanics-grid's GridBoard (bounds plus unique occupied
 * cells). When mechanics-grid is wired into rules-board, [ShapeBoardGrid] and the
 * geometry in [ShapeBoardRules] are the only pieces integration should replace with
 * GridOccupancyEngine; the bag, scoring and outcome policies stay unchanged.
 */
data class ShapeBoardGrid(
    val size: Int,
    val occupied: Set<GridPosition>,
) {
    init {
        require(size in MIN_SIZE..MAX_SIZE) { "size must be in $MIN_SIZE..$MAX_SIZE, was $size" }
        require(occupied.all { it.row in 0 until size && it.column in 0 until size }) {
            "occupied cells must lie inside the ${size}x$size grid"
        }
    }

    fun contains(position: GridPosition): Boolean =
        position.row in 0 until size && position.column in 0 until size

    companion object {
        const val MIN_SIZE = 5
        const val MAX_SIZE = 16

        fun empty(size: Int): ShapeBoardGrid = ShapeBoardGrid(size, emptySet())
    }
}

/**
 * One offered shape from the deterministic bag. [id] is unique within a state and
 * stable across restore; opening-hand offers use the "h<slot>" namespace and refilled
 * offers the "r<drawIndex>" namespace.
 */
data class ShapeOffer(
    val id: String,
    val shapeId: ShapeId,
) {
    init {
        require(id.isNotBlank()) { "offer id must not be blank" }
    }
}

/**
 * Win/loss policy of a level: [Endless] is the default score mode that can only be
 * lost, [Lines] is the finite variant won by clearing [toWin] lines in total.
 */
sealed interface ShapeBoardTarget {
    data object Endless : ShapeBoardTarget

    data class Lines(val toWin: Int) : ShapeBoardTarget {
        init {
            require(toWin >= 1) { "toWin must be at least 1, was $toWin" }
        }
    }
}

/**
 * Immutable shape_board snapshot.
 *
 * [offers] is the currently held hand of unplaced offers; [nextBagIndex] is the next
 * bag draw index, which — together with the level's seed and level index — fully
 * determines every future offer, so restore preserves it. [score], [linesCleared] and
 * [placements] accumulate over accepted actions.
 *
 * Outcome invariants encode the mode rules structurally: a WON state requires a
 * reached Lines target (endless games never win), a LOST state must not contradict a
 * reached target (win takes precedence), and a RUNNING game always holds at least one
 * offer (hands refill before the outcome is evaluated).
 */
data class ShapeBoardState(
    val grid: ShapeBoardGrid,
    val offers: List<ShapeOffer>,
    val nextBagIndex: Int,
    val target: ShapeBoardTarget,
    val score: Long = 0L,
    val linesCleared: Int = 0,
    val placements: Int = 0,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(nextBagIndex >= 0) { "nextBagIndex must be non-negative, was $nextBagIndex" }
        require(score >= 0L) { "score must be non-negative, was $score" }
        require(linesCleared >= 0) { "linesCleared must be non-negative, was $linesCleared" }
        require(placements >= 0) { "placements must be non-negative, was $placements" }
        require(offers.map { it.id }.distinct().size == offers.size) { "offer ids must be unique" }
        when (outcome) {
            Outcome.RUNNING -> require(offers.isNotEmpty()) { "a running game must hold at least one offer" }
            Outcome.WON -> {
                val lines = target as? ShapeBoardTarget.Lines
                require(lines != null && linesCleared >= lines.toWin) {
                    "WON requires a reached Lines target, was $linesCleared with $target"
                }
            }
            Outcome.LOST -> {
                val lines = target as? ShapeBoardTarget.Lines
                require(lines == null || linesCleared < lines.toWin) {
                    "LOST contradicts the reached Lines target $linesCleared with $target"
                }
            }
        }
    }
}

/**
 * Player intents. [Place] anchors the transformed footprint so its normalized
 * top-left cell lands on (row, column); [rotation] is a quarter turn clockwise in
 * 0..3. Coordinates are grid cells, not screen positions.
 */
sealed interface ShapeBoardAction {
    data class Place(
        val offerId: String,
        val rotation: Int,
        val row: Int,
        val column: Int,
    ) : ShapeBoardAction
}

/**
 * No step-emitted change records: shape_board is fully discrete and
 * [ShapeBoardController.step] is a documented no-op, so no change subtypes exist.
 * The type only completes the generic GameController contract.
 */
sealed interface ShapeBoardChange
