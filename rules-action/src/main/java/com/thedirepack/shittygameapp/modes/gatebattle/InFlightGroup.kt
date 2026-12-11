package com.thedirepack.shittygameapp.modes.gatebattle

/**
 * One produced integer group currently moving through the gate track.
 *
 * A group occupies exactly one slot (at most one group per slot), carries a
 * strictly positive strength, and damages a target at most once in its
 * lifetime: it is removed from the pipeline the moment it resolves.
 */
data class InFlightGroup(
    val id: String,
    val slot: Int,
    val strength: Int,
) {
    init {
        require(id.isNotBlank()) { "group id must not be blank" }
        require(slot >= 0) { "slot must be non-negative" }
        require(strength > 0) { "in-flight strength must be positive, was $strength" }
    }
}
