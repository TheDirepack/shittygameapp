package com.thedirepack.shittygameapp.modes.traytriples

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import kotlin.random.Random

/**
 * Deterministic generator for tray triples.
 *
 * Board: a fixed [GRID_COLS] x [GRID_ROWS] grid of cells; items from several categories
 * are stacked into cells in multiple layers. All randomness comes from a SplitMix64 mix
 * of [seed] and [levelIndex]; no platform-global randomness is used.
 *
 * Solvability is constructive: a tap order is chosen first (category triples shuffled),
 * then items are assigned to cells round-robin and stacked so that, within each cell,
 * the item tapped earliest in that order sits on top. Every prefix of the tap order is
 * therefore playable, and triple-by-triple tapping never fills the tray past three, so
 * the emitted witness always reaches a legal win through the real controller. The
 * witness is replayable tap-for-tap via [TrayTriplesAction.Tap].
 *
 * From [LOCK_START] an item's lock count is its own triple index (capped by [MAX_LOCK]):
 * when the witness reaches that triple, exactly that many earlier triples have already
 * cleared, so every lock has already thawed. Locked items therefore cost taps elsewhere
 * first without ever gating the witness.
 */
class TrayTriplesGenerator : ModeLevelGenerator<TrayTriplesState, TrayTriplesAction> {
    override val id: String = GAME_ID
    override val version: Int = GENERATOR_VERSION

    override fun generate(seed: Long, levelIndex: Int): GameLevel<TrayTriplesState, TrayTriplesAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val rng = Random(mixSeed(seed, levelIndex))

        val categoryCount = 3 + (levelIndex % 3)
        val triplesPerCategory = 2 + ((levelIndex / 3) % 2)

        // Raw items: 3 * triplesPerCategory items per category, unique ids.
        var nextId = 0
        val itemCategory = LinkedHashMap<String, Int>()
        for (category in 1..categoryCount) {
            repeat(3 * triplesPerCategory) {
                itemCategory["item-%04d".format(nextId++)] = category
            }
        }

        // Tap order: shuffle within each category, chunk into triples, shuffle triples.
        val triples: List<List<String>> = itemCategory.entries
            .groupBy({ it.value }, { it.key })
            .flatMap { (_, ids) -> ids.shuffled(rng).chunked(3) }
            .shuffled(rng)
        val tapOrder: List<String> = triples.flatten()
        val tripleIndexOf: Map<String, Int> = triples.withIndex()
            .flatMap { (index, triple) -> triple.map { it to index } }
            .toMap()

        // Assign cells round-robin over a shuffled cell list; tap-order position
        // decides the stack: earliest-tapped sits on top (highest layer) per cell.
        val shuffledCells = (0 until GRID_COLS * GRID_ROWS)
            .shuffled(rng)
            .map { (it % GRID_COLS) to (it / GRID_COLS) }
        val solutionIndex = tapOrder.withIndex().associate { (index, id) -> id to index }
        val cellOf = HashMap<String, Pair<Int, Int>>(tapOrder.size)
        tapOrder.forEachIndexed { index, itemId -> cellOf[itemId] = shuffledCells[index % shuffledCells.size] }

        val lockCap = if (levelIndex < LOCK_START) 0 else minOf(MAX_LOCK, 1 + (levelIndex - LOCK_START) / LOCK_START)

        val byCell = HashMap<Pair<Int, Int>, MutableList<String>>()
        for (itemId in tapOrder) {
            byCell.getOrPut(cellOf.getValue(itemId)) { mutableListOf() }.add(itemId)
        }
        val items = ArrayList<TrayTriplesItem>(tapOrder.size)
        for ((cell, cellItems) in byCell) {
            val sortedByTap = cellItems.sortedBy { solutionIndex.getValue(it) }
            sortedByTap.forEachIndexed { position, itemId ->
                items += TrayTriplesItem(
                    id = itemId,
                    category = itemCategory.getValue(itemId),
                    cellX = cell.first,
                    cellY = cell.second,
                    layer = sortedByTap.size - 1 - position,
                    lockRemaining = minOf(tripleIndexOf.getValue(itemId), lockCap),
                )
            }
        }
        // Deterministic, level-authored board order.
        val boardItems = items.sortedBy { solutionIndex.getValue(it.id) }

        val initialState = TrayTriplesState(
            boardItems = boardItems,
            tray = emptyList(),
            outcome = Outcome.RUNNING,
        )
        val witness: List<GameWitnessStep<TrayTriplesAction>> =
            tapOrder.map { GameWitnessStep.Action(TrayTriplesAction.Tap(it)) }

        return GameLevel(
            gameId = GAME_ID,
            rulesVersion = TrayTriplesMode.RULES_VERSION,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = witness,
        )
    }

    private fun mixSeed(seed: Long, levelIndex: Int): Long {
        var z = seed + SPLITMIX_GAMMA * (levelIndex.toLong() + 1L)
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return z xor (z ushr 31)
    }

    companion object {
        const val GAME_ID: String = "tray_triples"
        const val GENERATOR_VERSION: Int = 1
        const val GRID_COLS: Int = 5
        const val GRID_ROWS: Int = 4

        /** First level that locks any item. */
        const val LOCK_START = 3

        /** Highest lock count any item can carry. */
        const val MAX_LOCK = 2

        // 0x9E3779B97F4A7C15 wrapped to a signed Long.
        private const val SPLITMIX_GAMMA: Long = -7046029254386353131L
    }
}
