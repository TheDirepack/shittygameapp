package com.thedirepack.shittygameapp.modes.roperelease

/**
 * One cuttable tether between an anchor and the payload. A null length is
 * initialized from the payload position on the first cut, including old saves.
 */
data class RopeJoint(
    val id: String,
    val anchorId: String,
    val cut: Boolean = false,
    val length: Long? = null,
) {
    init {
        require(id.isNotBlank()) { "joint id must not be blank" }
        require(anchorId.isNotBlank()) { "joint $id must reference an anchor" }
        require(length == null || length >= 0) { "joint length must be non-negative" }
    }
}
