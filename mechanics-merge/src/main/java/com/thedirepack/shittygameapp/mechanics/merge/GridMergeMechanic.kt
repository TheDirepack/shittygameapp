package com.thedirepack.shittygameapp.mechanics.merge

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem

/**
 * Canonical grid merge mechanic over [GridBoard].
 *
 * Applies the policy's proposed candidates in the stable order the policy
 * returned them, committing each candidate atomically: every input is removed
 * and the output is inserted exactly once, or the candidate is rejected whole
 * and the board stays exactly as the previous commit left it. A rejected
 * candidate never applies partially and never consumes anything, so its
 * inputs stay available to later candidates in the same step.
 *
 * A candidate is rejected when any of these hold:
 *  - an input id is missing from the live board,
 *  - an input was already consumed by an earlier commit in this resolution
 *    step (one use per input per step; a committed output is a new item and
 *    may itself be consumed by a later candidate),
 *  - the output id collides with any id seen in this step: every original
 *    board id, freed input id, and previously committed output id,
 *  - the output footprint is invalid: out of bounds, on an obstacle, or
 *    overlapping a live cell that does not belong to this candidate's own
 *    inputs. Own input cells may be kept or vacated freely; cells of any
 *    other item, including inputs of later pending candidates and committed
 *    outputs, are off limits. This one live-occupancy check is what rejects
 *    overlapping candidates: the earlier commit lands first, the later
 *    proposal no longer finds its cells free.
 *
 * Rejections skip exactly one candidate; resolution continues with the rest
 * in stable order. Changes are returned in commit order, each carrying the
 * complete input id list and the complete output item. The result board keeps
 * surviving items in their original order followed by still-live outputs in
 * commit order.
 *
 * Knows no game: compatibility, group formation, output value, and output
 * cells are policy decisions; this mechanic owns commit safety only.
 */
class GridMergeMechanic : MergeMechanic {

    override fun <T> resolve(board: GridBoard<T>, policy: MergePolicy<T>): MergeResult<T> {
        val candidates = policy.propose(board)
        if (candidates.isEmpty()) return MergeResult(board, emptyList())

        val liveById = LinkedHashMap<String, GridItem<T>>()
        for (item in board.items) {
            liveById[item.id] = item
        }
        val seenIds: MutableSet<String> = liveById.keys.toMutableSet()
        val consumedIds = mutableSetOf<String>()
        val committed = mutableListOf<MergeChange<T>>()

        for (candidate in candidates) {
            if (!isCommittable(candidate, liveById, consumedIds, seenIds, board)) continue
            for (input in candidate.inputs) {
                liveById.remove(input.id)
                consumedIds += input.id
            }
            liveById[candidate.output.id] = candidate.output
            seenIds += candidate.output.id
            committed += MergeChange(candidate.inputs.map { it.id }, candidate.output)
        }
        if (committed.isEmpty()) return MergeResult(board, emptyList())

        val survivors = board.items.filter { it.id !in consumedIds }
        val liveOutputs = committed.map { it.output }.filter { it.id in liveById }
        return MergeResult(board.copy(items = survivors + liveOutputs), committed)
    }

    /** Full commit-safety validation of one candidate against the live state. */
    private fun <T> isCommittable(
        candidate: MergeCandidate<T>,
        liveById: Map<String, GridItem<T>>,
        consumedIds: Set<String>,
        seenIds: Set<String>,
        board: GridBoard<T>,
    ): Boolean {
        val inputIds = candidate.inputs.mapTo(HashSet()) { it.id }
        for (id in inputIds) {
            if (id !in liveById) return false // missing input
            if (id in consumedIds) return false // reuse within this resolution step
        }
        if (candidate.output.id in seenIds) return false // output id collision
        for (cell in candidate.output.cells) {
            if (cell.row !in 0 until board.height) return false
            if (cell.column !in 0 until board.width) return false
            if (cell in board.obstacles) return false
        }
        val blockedByOthers = HashSet<GridPosition>()
        for (item in liveById.values) {
            if (item.id in inputIds) continue // own inputs are vacated by this commit
            blockedByOthers.addAll(item.cells)
        }
        return candidate.output.cells.none { it in blockedByOthers }
    }
}
