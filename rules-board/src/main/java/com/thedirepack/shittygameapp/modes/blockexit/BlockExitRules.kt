package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import com.thedirepack.shittygameapp.mechanics.grid.GridOccupancyEngine

/**
 * Movement and exit policy for block-exit pieces. Occupancy and atomic footprint
 * commits use the canonical mechanics-grid engine; this file owns only sweeping,
 * exit matching and stable cell ordering.
 */
internal object BlockExitRules {

    sealed interface SlideOutcome {
        data class Slid(val piece: BlockExitPiece) : SlideOutcome

        data class Exited(val exit: Exit) : SlideOutcome

        data class Rejected(val code: BlockExitRejection) : SlideOutcome
    }

    fun slide(state: BlockExitState, piece: BlockExitPiece, direction: Direction, distance: Int): SlideOutcome {
        val occupancy = occupancyFor(state)
        var cells = piece.cells
        val maxSteps = minOf(distance, state.width + state.height + piece.cells.size + 1)
        repeat(maxSteps) {
            val next = cells.map {
                GridPosition(it.row + direction.rowDelta, it.column + direction.columnDelta)
            }
            val crossesBoundary = next.any {
                it.row !in 0 until state.height || it.column !in 0 until state.width
            }
            if (crossesBoundary) {
                return resolveExit(state, piece, direction)
            }
            val moved = occupancy.move(piece.id, next.toSet())
            if (!moved.accepted) return SlideOutcome.Rejected(BlockExitRejection.BLOCKED)
            cells = sortedCells(moved.board.items.first { it.id == piece.id }.cells)
        }
        return SlideOutcome.Slid(piece.copy(cells = cells))
    }

    fun removeFromBoard(state: BlockExitState, pieceId: String): BlockExitState {
        val result = occupancyFor(state).remove(pieceId)
        check(result.accepted) { "cannot remove missing piece $pieceId" }
        return state.copy(pieces = result.board.items.map { it.value })
    }

    private fun resolveExit(state: BlockExitState, piece: BlockExitPiece, direction: Direction): SlideOutcome {
        val horizontal = direction == Direction.LEFT || direction == Direction.RIGHT
        val lineValues = piece.cells.map { if (horizontal) it.row else it.column }.distinct()
        if (lineValues.size != 1) return SlideOutcome.Rejected(BlockExitRejection.EXIT_NOT_ALIGNED)
        val line = lineValues.single()
        val candidates = state.exits.filter { it.side == direction && it.index == line }
        if (candidates.isEmpty()) return SlideOutcome.Rejected(BlockExitRejection.EXIT_NOT_ALIGNED)
        val match = candidates.firstOrNull { it.color == piece.color }
            ?: return SlideOutcome.Rejected(BlockExitRejection.EXIT_COLOR_MISMATCH)
        return SlideOutcome.Exited(match)
    }

    fun sortedCells(cells: Set<GridPosition>): List<GridPosition> =
        cells.sortedWith(compareBy({ it.row }, { it.column }))

    private fun occupancyFor(state: BlockExitState): GridOccupancyEngine<BlockExitPiece> =
        GridOccupancyEngine(
            GridBoard(
                width = state.width,
                height = state.height,
                items = state.pieces.map { piece -> GridItem(piece.id, piece.cells.toSet(), piece) },
            ),
        )
}
