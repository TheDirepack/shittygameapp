package com.thedirepack.shittygameapp.modes.connectpairs

/**
 * Stable change records for connect_pairs. connect_pairs is a fully discrete game: all
 * work happens synchronously inside [com.thedirepack.shittygameapp.core.GameController.dispatch],
 * so [com.thedirepack.shittygameapp.core.GameController.step] is a documented no-op and
 * never emits these. They are the change vocabulary recorded for dispatched work and for
 * future step-based pipelines.
 */
sealed interface ConnectPairsChange {
    data class PathStarted(val pairId: Int, val cell: Int) : ConnectPairsChange

    data class PathExtended(val pairId: Int, val cell: Int, val completed: Boolean) : ConnectPairsChange

    data class PathRetraced(val pairId: Int, val removedCell: Int) : ConnectPairsChange

    data class PathErased(val pairId: Int, val removedCells: List<Int>) : ConnectPairsChange
}
