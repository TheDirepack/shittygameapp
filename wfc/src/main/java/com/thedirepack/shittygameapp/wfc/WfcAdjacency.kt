package com.thedirepack.shittygameapp.wfc

/** Allowed neighbor IDs when looking from a source tile in the given direction. */
data class WfcAdjacency(
    val sourceId: String,
    val direction: WfcDirection,
    val allowedNeighborIds: Set<String>,
)
