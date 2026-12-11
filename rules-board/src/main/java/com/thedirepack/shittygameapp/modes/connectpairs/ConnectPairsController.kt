package com.thedirepack.shittygameapp.modes.connectpairs

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Controller for connect_pairs. The game is fully discrete: all work happens inside
 * [dispatch]; [step] is a documented no-op that never mutates state and emits no changes.
 *
 * Rejection order for [dispatch]: GAME_FINISHED first, then per-action checks
 * (INVALID_PAIR, OUT_OF_BOUNDS, ALREADY_CONNECTED, NOT_AN_ENDPOINT, NOT_ADJACENT,
 * BLOCKED_CELL, CELL_OCCUPIED, NOTHING_TO_RETRACE, NOTHING_TO_ERASE). Rejected actions
 * never mutate state; accepted actions produce the next immutable state in one step.
 *
 * Rules:
 * - A path starts on one of its pair's endpoints and grows by orthogonal single-cell
 *   steps. Paths never share cells with each other, never enter blocked cells, and never
 *   touch another pair's reserved endpoints, so crossing another color is impossible (a
 *   crossing would require sharing a cell).
 * - Drawing onto the matching endpoint completes the pair and clears the active pair.
 *   Several pairs may hold in-progress paths at once; [ConnectPairsAction.Draw] switches
 *   the active pair implicitly, and [ConnectPairsAction.Retrace] backs the active path up
 *   one cell, removing it entirely when only the start endpoint remains.
 * - Win when every pair is connected and every required cell is covered. There is no lose
 *   condition, so LOST is unused; an unfinished board is merely still running. Win takes
 *   precedence, and terminal states reject all further actions without mutation.
 * - A restored state is used verbatim: its outcome, paths, active pair and move count are
 *   preserved, never recomputed.
 */
class ConnectPairsController(
    override val level: GameLevel<ConnectPairsState, ConnectPairsAction>,
    restoredState: ConnectPairsState? = null,
) : GameController<ConnectPairsState, ConnectPairsAction, ConnectPairsChange> {

    private var currentState: ConnectPairsState

    init {
        val restored = restoredState
        currentState = if (restored != null) {
            require(
                restored.width == level.initialState.width &&
                    restored.height == level.initialState.height,
            ) {
                "restored state is ${restored.width}x${restored.height}, expected " +
                    "${level.initialState.width}x${level.initialState.height}"
            }
            restored
        } else {
            level.initialState
        }
    }

    override val state: ConnectPairsState
        get() = currentState

    override fun dispatch(action: ConnectPairsAction): GameActionResult<ConnectPairsState> {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return rejected(s, ConnectPairsRejection.GAME_FINISHED)
        }
        return when (action) {
            is ConnectPairsAction.Draw -> dispatchDraw(s, action)
            ConnectPairsAction.Retrace -> dispatchRetrace(s)
            is ConnectPairsAction.Erase -> dispatchErase(s, action)
        }
    }

    override fun step(): GameStepResult<ConnectPairsState, ConnectPairsChange> =
        // Fully discrete game: no automatic work exists, so step never mutates
        // and reports no changes.
        GameStepResult(currentState, emptyList())

    private fun dispatchDraw(
        s: ConnectPairsState,
        action: ConnectPairsAction.Draw,
    ): GameActionResult<ConnectPairsState> {
        if (action.pairId < 0 || action.pairId >= s.pairCount) {
            return rejected(s, ConnectPairsRejection.INVALID_PAIR)
        }
        if (!ConnectPairsRules.inBounds(s.width, s.height, action.cell)) {
            return rejected(s, ConnectPairsRejection.OUT_OF_BOUNDS)
        }
        val existing = s.paths[action.pairId] ?: return startPath(s, action.pairId, action.cell)
        if (ConnectPairsRules.isPathComplete(s.pairEndpoints.getValue(action.pairId), existing)) {
            return rejected(s, ConnectPairsRejection.ALREADY_CONNECTED)
        }
        return extendPath(s, action.pairId, existing, action.cell)
    }

    private fun startPath(
        s: ConnectPairsState,
        pairId: Int,
        cell: Int,
    ): GameActionResult<ConnectPairsState> {
        if (cell !in s.pairEndpoints.getValue(pairId)) {
            return rejected(s, ConnectPairsRejection.NOT_AN_ENDPOINT)
        }
        // An endpoint of a pair without a path is always free: endpoints can never be
        // blocked (state invariant) and no path may ever cover a reserved endpoint.
        val newPaths = s.paths + (pairId to listOf(cell))
        return accept(s, newPaths, activePair = pairId)
    }

    private fun extendPath(
        s: ConnectPairsState,
        pairId: Int,
        path: List<Int>,
        cell: Int,
    ): GameActionResult<ConnectPairsState> {
        val head = path.last()
        if (!ConnectPairsRules.areOrthogonallyAdjacent(s.width, s.height, head, cell)) {
            return rejected(s, ConnectPairsRejection.NOT_ADJACENT)
        }
        if (cell in s.blockedCells) {
            return rejected(s, ConnectPairsRejection.BLOCKED_CELL)
        }
        val matching = ConnectPairsRules.otherEndpoint(s.pairEndpoints.getValue(pairId), path.first())
        val completes = cell == matching
        if (cell in s.pathCells || (!completes && cell in s.endpoints.keys)) {
            return rejected(s, ConnectPairsRejection.CELL_OCCUPIED)
        }
        val newPaths = s.paths + (pairId to path + cell)
        return accept(s, newPaths, activePair = if (completes) null else pairId)
    }

    private fun dispatchRetrace(s: ConnectPairsState): GameActionResult<ConnectPairsState> {
        val pairId = s.activePair
            ?: return rejected(s, ConnectPairsRejection.NOTHING_TO_RETRACE)
        val path = s.paths.getValue(pairId)
        val remaining = path.dropLast(1)
        val newPaths = if (remaining.isEmpty()) s.paths - pairId else s.paths + (pairId to remaining)
        // Retracing removes coverage, so it can never complete the win condition; a
        // RUNNING state stays RUNNING.
        currentState = s.copy(
            paths = newPaths,
            activePair = if (remaining.isEmpty()) null else pairId,
            movesMade = s.movesMade + 1,
            outcome = Outcome.RUNNING,
        )
        return GameActionResult(accepted = true, state = currentState, rejectionCode = null)
    }

    private fun dispatchErase(
        s: ConnectPairsState,
        action: ConnectPairsAction.Erase,
    ): GameActionResult<ConnectPairsState> {
        if (action.pairId < 0 || action.pairId >= s.pairCount) {
            return rejected(s, ConnectPairsRejection.INVALID_PAIR)
        }
        s.paths[action.pairId]
            ?: return rejected(s, ConnectPairsRejection.NOTHING_TO_ERASE)
        // Erasing removes coverage, so it can never complete the win condition.
        currentState = s.copy(
            paths = s.paths - action.pairId,
            activePair = if (s.activePair == action.pairId) null else s.activePair,
            movesMade = s.movesMade + 1,
            outcome = Outcome.RUNNING,
        )
        return GameActionResult(accepted = true, state = currentState, rejectionCode = null)
    }

    private fun accept(
        s: ConnectPairsState,
        newPaths: Map<Int, List<Int>>,
        activePair: Int?,
    ): GameActionResult<ConnectPairsState> {
        val pathCells = newPaths.values.flatten().toSet()
        val won = ConnectPairsRules.isWon(s.pairEndpoints, newPaths, s.requiredCells, pathCells)
        currentState = s.copy(
            paths = newPaths,
            activePair = activePair,
            movesMade = s.movesMade + 1,
            outcome = if (won) Outcome.WON else Outcome.RUNNING,
        )
        return GameActionResult(accepted = true, state = currentState, rejectionCode = null)
    }

    private fun rejected(s: ConnectPairsState, code: String): GameActionResult<ConnectPairsState> =
        GameActionResult(accepted = false, state = s, rejectionCode = code)
}
