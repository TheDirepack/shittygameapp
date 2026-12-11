package com.thedirepack.shittygameapp.modes.roperelease

/**
 * One cuttable rope joint between an anchor and the payload. While at least one
 * uncut joint exists the payload stays suspended at its spawn position; the tick
 * the last joint is cut the payload transitions to free fall with zero velocity.
 */
data class RopeJoint(
    val id: String,
    val anchorId: String,
    val cut: Boolean = false,
) {
    init {
        require(id.isNotBlank()) { "joint id must not be blank" }
        require(anchorId.isNotBlank()) { "joint $id must reference an anchor" }
    }
}
