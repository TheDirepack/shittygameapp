package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GridPosition
import kotlin.random.Random

/**
 * Reverse-construction layout for block_exit.
 *
 * Pieces are placed entry-free: starting from an empty board, each required piece is placed
 * in its resting position such that the entire sweep from that position to its exit is empty
 * of everything already placed. Because later placements must avoid earlier ones (their sweeps
 * included), replaying the placements in reverse order is always a legal solution: when a
 * piece's turn comes to exit, everything placed after it has already left, and everything
 * placed before it kept its sweep clear at placement time. Blockers are placed first so every
 * required sweep avoids them, and they never leave the board.
 *
 * The result is a level whose witness is known by construction; the generator still replays
 * it through the real controller as a checked proof.
 */
internal object BlockExitLayoutBuilder {

    private const val MAX_ATTEMPTS = 60
    private const val COLOR_COUNT = 3

    class Layout(
        val width: Int,
        val height: Int,
        val exits: List<Exit>,
        val pieces: List<BlockExitPiece>,
        val witness: List<BlockExitAction>,
    )

    fun build(seed: Long, levelIndex: Int): Layout {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        for (attempt in 0 until MAX_ATTEMPTS) {
            val layout = tryBuild(Random(mix(seed, levelIndex.toLong() * 1000 + attempt)), levelIndex)
            if (layout != null) return layout
        }
        return fallback()
    }

    private fun tryBuild(rnd: Random, levelIndex: Int): Layout? {
        val size = 6 + minOf(2, levelIndex / 3)
        val requiredCount = 3 + (levelIndex % 3)
        val blockerCount = 1 + (levelIndex % 2)
        val decoyExitCount = 1 + (levelIndex % 2)

        val occupied = Array(size) { BooleanArray(size) }
        val pieces = mutableListOf<BlockExitPiece>()
        var nextId = 1
        fun newPieceId() = "p${nextId++}"

        fun cellsFree(cells: List<GridPosition>) =
            cells.all { it.row in 0 until size && it.column in 0 until size && !occupied[it.row][it.column] }

        fun markOccupied(cells: List<GridPosition>) = cells.forEach { occupied[it.row][it.column] = true }

        // --- exits -------------------------------------------------------------
        val allSlots = buildList {
            for (i in 0 until size) {
                add(Direction.LEFT to i)
                add(Direction.RIGHT to i)
                add(Direction.UP to i)
                add(Direction.DOWN to i)
            }
        }.shuffled(rnd)
        val slots = ArrayDeque(allSlots)
        val requiredColors = (0 until requiredCount).map { (it % COLOR_COUNT) + 1 }.shuffled(rnd)

        val exits = mutableListOf<Exit>()
        var exitId = 1
        for (color in requiredColors.distinct()) {
            val (side, index) = slots.removeFirstOrNull() ?: return null
            exits += Exit("e${exitId++}", ColorId(color), side, index)
        }
        repeat(decoyExitCount) {
            val (side, index) = slots.removeFirstOrNull() ?: return@repeat
            exits += Exit("e${exitId++}", ColorId(1 + rnd.nextInt(COLOR_COUNT)), side, index)
        }

        // --- blockers (placed first so every required sweep avoids them) -------
        repeat(blockerCount) {
            var placed = false
            repeat(40) {
                if (placed) return@repeat
                val horizontal = rnd.nextBoolean()
                val len = 2 + rnd.nextInt(2)
                val row = rnd.nextInt(size)
                val col = rnd.nextInt(size)
                val cells = if (horizontal) {
                    if (col + len > size) return@repeat
                    (0 until len).map { GridPosition(row, col + it) }
                } else {
                    if (row + len > size) return@repeat
                    (0 until len).map { GridPosition(row + it, col) }
                }
                if (cellsFree(cells)) {
                    markOccupied(cells)
                    pieces += BlockExitPiece.of(newPieceId(), BlockExitPiece.BLOCKER_COLOR, required = false, cells)
                    placed = true
                }
            }
        }

        // --- required pieces (placement order; exit order is the reverse) ------
        val placementOrder = requiredColors.shuffled(rnd)
        val placedWithExit = mutableListOf<Pair<BlockExitPiece, Exit>>()
        for (color in placementOrder) {
            val candidates = exits.filter { it.color == ColorId(color) }
            var placed: Pair<BlockExitPiece, Exit>? = null
            repeat(120) {
                if (placed != null) return@repeat
                val exit = candidates[rnd.nextInt(candidates.size)]
                val len = 2 + rnd.nextInt(2)
                val pos: List<GridPosition> = when (exit.side) {
                    Direction.RIGHT -> {
                        val row = exit.index
                        val options = (0..size - len).filter { col -> (col until size).none { occupied[row][it] } }
                        options.randomOrNull(rnd)?.let { start -> (0 until len).map { GridPosition(row, start + it) } }
                    }
                    Direction.LEFT -> {
                        val row = exit.index
                        val options = (0..size - len).filter { start ->
                            (0 until start + len).none { occupied[row][it] }
                        }
                        options.randomOrNull(rnd)?.let { start -> (0 until len).map { GridPosition(row, start + it) } }
                    }
                    Direction.UP -> {
                        val col = exit.index
                        val options = (0..size - len).filter { start ->
                            (0 until start + len).none { occupied[it][col] }
                        }
                        options.randomOrNull(rnd)?.let { start -> (0 until len).map { GridPosition(start + it, col) } }
                    }
                    Direction.DOWN -> {
                        val col = exit.index
                        val options = (0..size - len).filter { start ->
                            (start until size).none { occupied[it][col] }
                        }
                        options.randomOrNull(rnd)?.let { start -> (0 until len).map { GridPosition(start + it, col) } }
                    }
                } ?: return@repeat
                markOccupied(pos)
                placed = BlockExitPiece.of(newPieceId(), ColorId(color), required = true, pos) to exit
            }
            if (placed == null) return null
            placedWithExit += placed!!
            pieces += placed!!.first
        }

        // Assign frozen ice counters on levelIndex >= 2 to later-exiting pieces.
        // Because `placedWithExit` is ordered reverse-of-witness, a piece at exitRank `r`
        // (0 = exits first) has `r` pieces guaranteed to exit before it, so freeze <= r is
        // 100% solvable by construction.
        val freezeBudget = if (levelIndex >= 2) (1 + (levelIndex - 2) / 3).coerceAtMost(3) else 0
        val frozenById = HashMap<String, Int>()
        if (freezeBudget > 0 && placedWithExit.size >= 2) {
            val exitOrdered = placedWithExit.asReversed()
            var assigned = 0
            for (exitRank in exitOrdered.indices.reversed()) {
                if (assigned >= freezeBudget || exitRank <= 0) break
                val piece = exitOrdered[exitRank].first
                val freezeCount = minOf(exitRank, 1 + (levelIndex / 3).coerceAtMost(2))
                frozenById[piece.id] = freezeCount
                assigned++
            }
        }
        val finalPieces = pieces.map { p ->
            val freeze = frozenById[p.id] ?: 0
            if (freeze > 0) p.copy(freezeRemaining = freeze) else p
        }

        val witness = placedWithExit.asReversed().map { (piece, exit) ->
            BlockExitAction.Slide(piece.id, exit.side, size * 2)
        }
        return Layout(size, size, exits, finalPieces, witness)
    }

    /** Guaranteed-solvable minimal board, used only if randomized construction keeps failing. */
    private fun fallback(): Layout {
        val exit = Exit("e1", ColorId(1), Direction.RIGHT, 3)
        val piece = BlockExitPiece.of(
            "p1", ColorId(1), required = true,
            listOf(GridPosition(3, 0), GridPosition(3, 1)),
        )
        return Layout(
            width = 6,
            height = 6,
            exits = listOf(exit),
            pieces = listOf(piece),
            witness = listOf(BlockExitAction.Slide("p1", Direction.RIGHT, 8)),
        )
    }

    private fun mix(seed: Long, salt: Long): Long {
        var z = seed + (salt + 1) * 0x9E3779B97F4A7C15uL.toLong()
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9uL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBuL.toLong()
        return z xor (z ushr 31)
    }
}
