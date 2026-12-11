package com.thedirepack.shittygameapp.modes.sandpits

/**
 * A movable receiver ("pit") sitting on the rail below the field. Receivers are deliberately
 * not grid cells: they own a horizontal mouth span, a color, and a finite capacity, and the
 * player slides them one column at a time.
 *
 * Invariants: mouth fully inside `[0, fieldWidth)` is enforced by the owning state, receivers
 * never overlap and are ordered by [column]. [filled] never exceeds [capacity].
 */
data class PitReceiver(
    val id: String,
    val color: Int,
    val column: Int,
    val mouthWidth: Int,
    val capacity: Int,
    val filled: Int = 0,
) {
    init {
        require(id.isNotBlank()) { "receiver id must not be blank" }
        require(color > 0) { "receiver color must be a positive palette index" }
        require(column >= 0) { "receiver column must be >= 0" }
        require(mouthWidth >= 1) { "mouth width must be >= 1" }
        require(capacity >= 1) { "capacity must be >= 1" }
        require(filled in 0..capacity) { "filled must be within [0, capacity]" }
    }

    /** First column covered by the mouth, inclusive. */
    val mouthStart: Int get() = column

    /** One past the last column covered by the mouth. */
    val mouthEnd: Int get() = column + mouthWidth

    val remaining: Int get() = capacity - filled

    val isFull: Boolean get() = filled >= capacity
}
