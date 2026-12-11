package com.thedirepack.shittygameapp.modes.collectrun

/** Breadth-first search over the walkable cells (non-wall, in bounds). Deterministic neighbour order. */
internal object CollectRunPathing {

    private val dx = intArrayOf(1, -1, 0, 0)
    private val dy = intArrayOf(0, 0, 1, -1)

    fun reachable(width: Int, height: Int, walls: Set<Cell>, start: Cell): Set<Cell> {
        val seen = LinkedHashSet<Cell>()
        val queue = ArrayDeque<Cell>()
        if (start in walls || start.x !in 0 until width || start.y !in 0 until height) return seen
        seen += start
        queue.add(start)
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            for (i in 0 until 4) {
                val next = Cell(cell.x + dx[i], cell.y + dy[i])
                if (next.x !in 0 until width || next.y !in 0 until height) continue
                if (next in walls || next in seen) continue
                seen += next
                queue.add(next)
            }
        }
        return seen
    }

    /**
     * Shortest path from [start] to the nearest cell in [targets] (by BFS layer order with stable
     * neighbour ordering), or null when unreachable. The returned list excludes [start] and ends on
     * the target cell.
     */
    fun nearestPath(width: Int, height: Int, walls: Set<Cell>, start: Cell, targets: Set<Cell>): List<Cell>? {
        if (start in targets) return emptyList()
        val cameFrom = HashMap<Cell, Cell?>()
        val queue = ArrayDeque<Cell>()
        cameFrom[start] = null
        queue.add(start)
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            for (i in 0 until 4) {
                val next = Cell(cell.x + dx[i], cell.y + dy[i])
                if (next.x !in 0 until width || next.y !in 0 until height) continue
                if (next in walls || cameFrom.containsKey(next)) continue
                cameFrom[next] = cell
                if (next in targets) {
                    val path = ArrayList<Cell>()
                    var cursor: Cell? = next
                    while (cursor != null && cursor != start) {
                        path.add(cursor)
                        cursor = cameFrom[cursor]
                    }
                    path.reverse()
                    return path
                }
                queue.add(next)
            }
        }
        return null
    }

    /** Stable 4-way direction between orthogonally adjacent cells, or null if not adjacent. */
    fun directionBetween(from: Cell, to: Cell): CollectRunDirection? = when {
        to.x == from.x + 1 && to.y == from.y -> CollectRunDirection.RIGHT
        to.x == from.x - 1 && to.y == from.y -> CollectRunDirection.LEFT
        to.y == from.y + 1 && to.x == from.x -> CollectRunDirection.DOWN
        to.y == from.y - 1 && to.x == from.x -> CollectRunDirection.UP
        else -> null
    }
}
