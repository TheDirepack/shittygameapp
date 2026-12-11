package com.thedirepack.shittygameapp.wfc

/** Direction offsets and their opposites, shared by propagation and validation. */
internal object WfcDirections {
    val offsets: Map<WfcDirection, Pair<Int, Int>> = mapOf(
        WfcDirection.NORTH to (-1 to 0),
        WfcDirection.EAST to (0 to 1),
        WfcDirection.SOUTH to (1 to 0),
        WfcDirection.WEST to (0 to -1),
    )

    val opposites: Map<WfcDirection, WfcDirection> = mapOf(
        WfcDirection.NORTH to WfcDirection.SOUTH,
        WfcDirection.EAST to WfcDirection.WEST,
        WfcDirection.SOUTH to WfcDirection.NORTH,
        WfcDirection.WEST to WfcDirection.EAST,
    )

    /** Fixed iteration order so propagation is deterministic. */
    val all: List<WfcDirection> = listOf(
        WfcDirection.NORTH,
        WfcDirection.EAST,
        WfcDirection.SOUTH,
        WfcDirection.WEST,
    )
}
