package com.thedirepack.shittygameapp.mechanics.merge

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem

/** 2048-like consumer: single-cell tiles of equal value merge with the nearest right/down partner. */
class AdjacentPairMergePolicy : MergePolicy<Int> {
    override fun propose(board: GridBoard<Int>): List<MergeCandidate<Int>> {
        val byCell = HashMap<GridPosition, GridItem<Int>>()
        for (item in board.items) {
            if (item.cells.size == 1) byCell[item.cells.first()] = item
        }
        val used = HashSet<String>()
        val candidates = mutableListOf<MergeCandidate<Int>>()
        val ordered = board.items
            .filter { it.cells.size == 1 }
            .sortedWith(compareBy({ it.cells.first().row }, { it.cells.first().column }, { it.id }))
        for (item in ordered) {
            if (item.id in used) continue
            val pos = item.cells.first()
            val neighborPositions = listOf(
                GridPosition(pos.row, pos.column + 1),
                GridPosition(pos.row + 1, pos.column),
            )
            for (neighborPos in neighborPositions) {
                val other = byCell[neighborPos] ?: continue
                if (other.id == item.id || other.id in used) continue
                if (other.value != item.value) continue
                candidates += MergeCandidate(
                    inputs = listOf(item, other),
                    output = GridItem("merge-${item.id}-${other.id}", setOf(pos), item.value + other.value),
                )
                used += item.id
                used += other.id
                break
            }
        }
        return candidates
    }
}

/** Physics-style consumer: any touching bodies (including multi-cell) of equal value fuse into one body occupying the union of their cells. */
class ContactUnionMergePolicy : MergePolicy<Int> {
    override fun propose(board: GridBoard<Int>): List<MergeCandidate<Int>> {
        val items = board.items
        val adjacency: List<Set<Int>> = items.indices.map { i ->
            items.indices.filter { j ->
                j != i && items[i].value == items[j].value && touches(items[i].cells, items[j].cells)
            }.toSet()
        }
        val visited = BooleanArray(items.size)
        val candidates = mutableListOf<MergeCandidate<Int>>()
        for (start in items.indices) {
            if (visited[start]) continue
            // Deterministic BFS in board order.
            val component = mutableListOf<Int>()
            val queue = ArrayDeque<Int>()
            queue.add(start)
            visited[start] = true
            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                component += current
                for (next in adjacency[current].sorted()) {
                    if (!visited[next]) {
                        visited[next] = true
                        queue.add(next)
                    }
                }
            }
            if (component.size < 2) continue
            val inputs = component.sorted().map { items[it] }
            candidates += MergeCandidate(
                inputs = inputs,
                output = GridItem(
                    id = "union-" + inputs.joinToString("-") { it.id },
                    cells = inputs.flatMap { it.cells }.toSet(),
                    value = inputs.sumOf { it.value },
                ),
            )
        }
        return candidates
    }

    private fun touches(a: Set<GridPosition>, b: Set<GridPosition>): Boolean {
        for (cell in a) {
            for (other in b) {
                val dr = kotlin.math.abs(cell.row - other.row)
                val dc = kotlin.math.abs(cell.column - other.column)
                if (dr + dc == 1) return true
            }
        }
        return false
    }
}
