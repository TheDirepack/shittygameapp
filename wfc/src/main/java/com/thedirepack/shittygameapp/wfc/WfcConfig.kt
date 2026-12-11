package com.thedirepack.shittygameapp.wfc

data class WfcConfig(
    val width: Int,
    val height: Int,
    val tiles: List<WfcTile>,
    val adjacency: List<WfcAdjacency>,
    val seed: Long,
) {
    init {
        require(width in 1..16 && height in 1..16)
        require(tiles.isNotEmpty())
        require(tiles.map { it.id }.distinct().size == tiles.size)
        val ids = tiles.map { it.id }.toSet()
        require(adjacency.all { it.sourceId in ids && ids.containsAll(it.allowedNeighborIds) })
    }
}
