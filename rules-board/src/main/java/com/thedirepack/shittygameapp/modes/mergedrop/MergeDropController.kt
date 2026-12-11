package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.mechanics.grid.GridItem

/**
 * Controller for merge_drop: an endless score mode lost when no move or merge is
 * legal. Slides are atomic — a no-op slide is rejected without touching the board,
 * score, rng or undo snapshot — and terminal states reject every action without
 * mutation. A restored state is preserved verbatim, including its undo snapshot and
 * future spawn stream; outcomes are never recomputed during restore.
 */
class MergeDropController(
    override val level: GameLevel<MergeDropState, MergeDropAction>,
    initialState: MergeDropState,
) : GameController<MergeDropState, MergeDropAction, MergeDropChange> {

    private val slidePolicy = MergeDropSlidePolicy()
    private var current: MergeDropState = initialState
    private var recordedChanges: List<MergeDropChange> = emptyList()

    override val state: MergeDropState
        get() = current

    /** Change records from the most recent dispatch; empty before any dispatch and after rejection. */
    val lastChanges: List<MergeDropChange>
        get() = recordedChanges

    override fun dispatch(action: MergeDropAction): GameActionResult<MergeDropState> {
        val before = current
        if (before.outcome != Outcome.RUNNING) {
            return rejected(before, MergeDropRejection.GAME_FINISHED)
        }
        return when (action) {
            is MergeDropAction.Slide -> dispatchSlide(before, action.direction)
            MergeDropAction.Undo -> dispatchUndo(before)
        }
    }

    /** merge_drop is fully discrete: automatic work is a documented no-op. */
    override fun step(): GameStepResult<MergeDropState, MergeDropChange> =
        GameStepResult(current, emptyList())

    private fun dispatchUndo(before: MergeDropState): GameActionResult<MergeDropState> {
        val snapshot = before.undo ?: return rejected(before, MergeDropRejection.NOTHING_TO_UNDO)
        val restored = MergeDropState(
            board = snapshot.board,
            score = snapshot.score,
            rng = snapshot.rng,
            nextItemId = snapshot.nextItemId,
            undo = null,
            outcome = Outcome.RUNNING,
        )
        current = restored
        recordedChanges = listOf(MergeDropChange.Undone(snapshot.board, snapshot.score))
        return accepted(restored)
    }

    private fun dispatchSlide(before: MergeDropState, direction: DropDirection): GameActionResult<MergeDropState> {
        val slide = slidePolicy.apply(before.board, direction, before.nextItemId)
        if (!slide.changed) {
            return rejected(before, MergeDropRejection.NO_EFFECT)
        }
        val scoreGained = MergeDropScoring.scoreGained(slide.mergeOutputs)
        val undoSnapshot = MergeDropUndo(before.board, before.score, before.rng, before.nextItemId)
        var board = slide.board
        var rng = before.rng
        var nextItemId = before.nextItemId + slide.mergeOutputs.size
        var spawnedTile: GridItem<Int>? = null
        // Spawns only after the board changed; skipped when the board filled up.
        val spawn = MergeDropSpawnPolicy.spawn(board, rng, nextItemId)
        if (spawn != null) {
            board = spawn.board
            rng = spawn.rng
            nextItemId = spawn.nextItemId
            spawnedTile = spawn.item
        }
        val outcome = if (slidePolicy.hasLegalMove(board, nextItemId)) Outcome.RUNNING else Outcome.LOST
        val updated = MergeDropState(
            board = board,
            score = before.score + scoreGained,
            rng = rng,
            nextItemId = nextItemId,
            undo = undoSnapshot,
            outcome = outcome,
        )
        current = updated
        recordedChanges = listOf(
            MergeDropChange.Slid(direction, slide.moved, slide.mergeOutputs, spawnedTile, scoreGained),
        )
        return accepted(updated)
    }

    private fun rejected(state: MergeDropState, code: String): GameActionResult<MergeDropState> {
        recordedChanges = emptyList()
        return GameActionResult(false, state, code)
    }

    private fun accepted(state: MergeDropState) = GameActionResult(true, state)
}
