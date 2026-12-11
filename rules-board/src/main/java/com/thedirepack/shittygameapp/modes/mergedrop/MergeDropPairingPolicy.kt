package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import com.thedirepack.shittygameapp.mechanics.merge.MergeCandidate
import com.thedirepack.shittygameapp.mechanics.merge.MergePolicy

/**
 * merge_drop pair-formation policy handed to the shared merge mechanic.
 *
 * Scanning each line front-to-back in movement order, every adjacent pair of equal,
 * sub-maximum tiles proposes one merge; both tiles are consumed, so each tile merges
 * at most once per action and proposals never overlap. Outputs are written into the
 * front input's cell; the second settle in [MergeDropSlidePolicy] closes the gaps.
 * Output ids come from the caller's [MergeDropState.nextItemId] sequence, so they
 * never collide with existing tiles. The mechanic owns commit safety.
 */
class MergeDropPairingPolicy(
    private val direction: DropDirection,
    private val tierPolicy: MergeDropTierPolicy,
    private val firstNewItemId: Long,
) : MergePolicy<Int> {

    override fun propose(board: GridBoard<Int>): List<MergeCandidate<Int>> {
        val tileByCell = HashMap<GridPosition, GridItem<Int>>(board.items.size)
        for (item in board.items) {
            require(item.cells.size == 1) { "merge_drop tiles are single-cell: ${item.id}" }
            tileByCell[item.cells.single()] = item
        }
        val candidates = mutableListOf<MergeCandidate<Int>>()
        var nextId = firstNewItemId
        for (line in movementLines(board)) {
            val tiles = line.mapNotNull(tileByCell::get)
            var index = 0
            while (index + 1 < tiles.size) {
                val front = tiles[index]
                val back = tiles[index + 1]
                if (tierPolicy.canMerge(front.value, back.value)) {
                    candidates += MergeCandidate(
                        inputs = listOf(front, back),
                        output = GridItem(
                            id = MergeDropState.tileId(nextId),
                            cells = setOf(front.cells.single()),
                            value = tierPolicy.mergedValue(front.value),
                        ),
                    )
                    nextId += 1
                    index += 2
                } else {
                    index += 1
                }
            }
        }
        return candidates
    }

    /** Lines in stable line order; cells front-to-back along [direction]. */
    private fun movementLines(board: GridBoard<Int>): List<List<GridPosition>> = when (direction) {
        DropDirection.LEFT, DropDirection.RIGHT ->
            (0 until board.height).map { row ->
                val columns = when (direction) {
                    DropDirection.LEFT -> 0 until board.width
                    else -> board.width - 1 downTo 0
                }
                columns.map { column -> GridPosition(row, column) }
            }
        DropDirection.UP, DropDirection.DOWN ->
            (0 until board.width).map { column ->
                val rows = when (direction) {
                    DropDirection.UP -> 0 until board.height
                    else -> board.height - 1 downTo 0
                }
                rows.map { row -> GridPosition(row, column) }
            }
    }
}
