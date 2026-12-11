package com.thedirepack.shittygameapp.modes.connectpairs

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a connect_pairs board.
 *
 * Cells are row-major indices in `0 until width * height`. [blockedCells] are walls no
 * path may ever cover. [endpoints] maps each pair's two endpoint cells to the pair id;
 * pair ids are contiguous `0 until pairCount`. [requiredCells] must be covered by paths
 * before the game can be won. [paths] maps a pair id to its ordered path cells, starting
 * on one of the pair's endpoints and ending on the matching endpoint once complete.
 * [activePair] is the pair [ConnectPairsAction.Retrace] applies to; it is non-null only
 * while that pair has an in-progress path.
 *
 * Structure is validated on construction, so a restored snapshot is always a coherent
 * board. The outcome is stored, not recomputed, so a restored state keeps whatever
 * outcome it was saved with.
 */
data class ConnectPairsState(
    val width: Int,
    val height: Int,
    val blockedCells: Set<Int>,
    val endpoints: Map<Int, Int>,
    val requiredCells: Set<Int>,
    val paths: Map<Int, List<Int>> = emptyMap(),
    val activePair: Int? = null,
    val movesMade: Int = 0,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        ConnectPairsValidation.validate(
            width = width,
            height = height,
            blockedCells = blockedCells,
            endpoints = endpoints,
            requiredCells = requiredCells,
            paths = paths,
            activePair = activePair,
        )
    }

    /** Number of endpoint pairs; pair ids run `0 until pairCount`. */
    val pairCount: Int
        get() = endpoints.values.distinct().size

    /** Endpoint cells per pair id, sorted for stable iteration. */
    val pairEndpoints: Map<Int, List<Int>> by lazy {
        ConnectPairsValidation.groupByPair(endpoints)
    }

    /** All cells currently covered by any path, including start endpoints. */
    val pathCells: Set<Int> by lazy {
        paths.values.flatten().toSet()
    }
}
