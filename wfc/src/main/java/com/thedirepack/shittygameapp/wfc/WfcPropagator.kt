package com.thedirepack.shittygameapp.wfc

/**
 * Arc-consistency propagation over the wave. A missing adjacency entry means every
 * neighbor tile is allowed; a present entry (including an empty set) is authoritative.
 * Both the source cell's entry for a direction and the neighbor's entry for the
 * opposite direction are enforced, because every changed cell revises its own
 * outgoing arcs, including the arc back into a cell that just changed.
 */
internal class WfcPropagator(config: WfcConfig) {
    private val tileCount = config.tiles.size
    private val tileIndices: Set<Int> = (0 until tileCount).toSet()

    /** Per tile index and direction: the allowed neighbor tile indices. Absent key = no entry (all neighbors allowed). */
    private val allowed: Array<Map<WfcDirection, Set<Int>>>

    init {
        val tileIds = config.tiles.mapIndexed { index, tile -> tile.id to index }.toMap()
        val resolved = Array(tileCount) { mutableMapOf<WfcDirection, Set<Int>>() }
        for (entry in config.adjacency) {
            val source = tileIds.getValue(entry.sourceId)
            // Deterministic: a later duplicate (source, direction) entry overrides an earlier one.
            resolved[source][entry.direction] =
                entry.allowedNeighborIds.map { tileIds.getValue(it) }.toSet()
        }
        allowed = Array(tileCount) { resolved[it].toMap() }
    }

    /**
     * Revision pass starting from [initial] (cells that just collapsed or changed).
     * Returns false when a cell's possibility set becomes empty.
     */
    fun propagate(wave: WfcWave, initial: List<Int>, budget: WfcBudget): Boolean {
        val queue = ArrayDeque(initial)
        val inQueue = BooleanArray(wave.cellCount) { it in initial }
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            inQueue[cell] = false
            val row = cell / wave.width
            val col = cell % wave.width
            for (direction in WfcDirections.all) {
                val (dr, dc) = WfcDirections.offsets.getValue(direction)
                val neighborRow = row + dr
                val neighborCol = col + dc
                if (neighborRow !in 0 until wave.height || neighborCol !in 0 until wave.width) continue
                val neighbor = neighborRow * wave.width + neighborCol
                val union = HashSet<Int>()
                for (tile in wave.possibilities(cell)) {
                    val entry = allowed[tile][direction]
                    if (entry == null) {
                        union.addAll(tileIndices)
                    } else {
                        union.addAll(entry)
                    }
                    if (union.size == tileCount) break
                }
                val removed = wave.restrict(neighbor, union)
                if (removed == -1) return false
                if (removed > 0) {
                    budget.consume()
                    if (!inQueue[neighbor]) {
                        queue.add(neighbor)
                        inQueue[neighbor] = true
                    }
                }
            }
        }
        return true
    }
}
