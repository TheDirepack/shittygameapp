package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.ColorId

/**
 * A one-cell-wide opening in the boundary wall. [side] is the direction a piece moves to
 * leave through this exit; [index] is the row for [Direction.LEFT]/[Direction.RIGHT] exits
 * and the column for [Direction.TOP]-style [Direction.UP]/[Direction.DOWN] exits.
 *
 * Exits are static level features: they are never added, moved, or recolored during play.
 * A piece may leave only through an exit whose side matches the movement direction and
 * whose [index] equals the piece's aligned line (row for horizontal exits, column for
 * vertical exits) and whose color matches the piece's color.
 */
data class Exit(
    val id: String,
    val color: ColorId,
    val side: Direction,
    val index: Int,
) {
    init {
        require(id.isNotBlank()) { "exit id must not be blank" }
        require(index >= 0) { "exit index must be >= 0" }
    }
}
