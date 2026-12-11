package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.drop.DropChange
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.mechanics.drop.DropMechanic
import com.thedirepack.shittygameapp.mechanics.drop.DropPolicy
import com.thedirepack.shittygameapp.mechanics.drop.GridDropMechanic
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import com.thedirepack.shittygameapp.mechanics.merge.GridMergeMechanic
import com.thedirepack.shittygameapp.mechanics.merge.MergeMechanic

/**
 * One merge_drop slide, composed from the shared mechanics exactly as
 * docs/MECHANICS_API.md prescribes for 2048-like movement:
 *
 * 1. directional drop/slide policy: [DropMechanic.settle] compacts every tile,
 * 2. pair merge policy: [MergeMechanic.resolve] commits the disjoint pairs proposed
 *    by [MergeDropPairingPolicy] (game policy: values and the tier cap),
 * 3. a second [DropMechanic.settle] closes the gaps the merges opened.
 *
 * The mechanics own occupancy, movement and commit safety; this class owns only
 * their composition plus changed/moved bookkeeping. A slide is one synchronous
 * action and the merge mechanic resolves exactly once per action, so each tile
 * merges at most once per action.
 */
class MergeDropSlidePolicy(
    private val drop: DropMechanic = GridDropMechanic(),
    private val merge: MergeMechanic = GridMergeMechanic(),
    private val tierPolicy: MergeDropTierPolicy = MergeDropTierPolicy(),
) {

    /**
     * Applies one slide and reports the resulting board, whether anything changed,
     * the committed merge outputs, and which surviving tiles relocated (stable
     * order by final row-major cell).
     */
    fun apply(board: GridBoard<Int>, direction: DropDirection, nextItemId: Long): MergeDropSlideOutcome {
        val before = board.items.associateBy { it.id }
        val compacted = drop.settle(board, direction, DropPolicy.allMovable()).board
        val pairing = MergeDropPairingPolicy(direction, tierPolicy, nextItemId)
        val resolved = merge.resolve(compacted, pairing)
        val settled = drop.settle(resolved.board, direction, DropPolicy.allMovable()).board
        val after = settled.items.associateBy { it.id }
        val moved = after.values.mapNotNull { item ->
            val previous = before[item.id] ?: return@mapNotNull null
            if (previous.cells == item.cells) {
                null
            } else {
                DropChange(item.id, previous.cells, item.cells)
            }
        }.sortedBy { change ->
            val cell = change.toCells.single()
            cell.row * board.width + cell.column
        }
        return MergeDropSlideOutcome(settled, before != after, resolved.changes.map { it.output }, moved)
    }

    /** True while any slide would change the board, i.e. a move or a merge is legal. */
    fun hasLegalMove(board: GridBoard<Int>, nextItemId: Long): Boolean =
        DropDirection.entries.any { apply(board, it, nextItemId).changed }
}

/** Result of one composed slide. */
data class MergeDropSlideOutcome(
    val board: GridBoard<Int>,
    val changed: Boolean,
    val mergeOutputs: List<GridItem<Int>>,
    val moved: List<DropChange>,
)
