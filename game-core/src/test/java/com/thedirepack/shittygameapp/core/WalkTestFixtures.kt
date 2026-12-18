package com.thedirepack.shittygameapp.core

/**
 * A tiny deterministic 1-D game used to exercise the generic simulation
 * infrastructure: walk to the target cell before the step budget runs out.
 *
 * Actions move one cell left or right; every action and every [WalkController.step]
 * costs one step of budget. Reaching the target wins; running out of budget loses.
 */
data class WalkState(
    val position: Int,
    val target: Int,
    val stepsLeft: Int,
    override val outcome: Outcome,
) : ModeState

sealed interface WalkAction {
    data object Left : WalkAction
    data object Right : WalkAction
}

class WalkController(
    override val level: GameLevel<WalkState, WalkAction>,
    initialState: WalkState,
) : GameController<WalkState, WalkAction, Unit> {
    private var current: WalkState = initialState
    override val state: WalkState get() = current

    override fun dispatch(action: WalkAction): GameActionResult<WalkState> {
        if (state.outcome != Outcome.RUNNING) {
            return GameActionResult(false, state, "GAME_FINISHED")
        }
        val delta = when (action) {
            WalkAction.Left -> -1
            WalkAction.Right -> 1
        }
        val next = state.copy(position = state.position + delta, stepsLeft = state.stepsLeft - 1)
        current = next.copy(
            outcome = when {
                next.position == state.target -> Outcome.WON
                next.stepsLeft <= 0 -> Outcome.LOST
                else -> Outcome.RUNNING
            },
        )
        return GameActionResult(true, current)
    }

    override fun step(): GameStepResult<WalkState, Unit> {
        val next = if (state.outcome == Outcome.RUNNING) {
            state.copy(stepsLeft = state.stepsLeft - 1).let {
                if (it.stepsLeft <= 0) it.copy(outcome = Outcome.LOST) else it
            }
        } else {
            state
        }
        current = next
        return GameStepResult(next, emptyList())
    }
}

/** Level and controller builders plus the generic search space for the walk game. */
internal object Walk {
    fun level(start: Int, target: Int, steps: Int): GameLevel<WalkState, WalkAction> = GameLevel(
        gameId = "walk",
        rulesVersion = 1,
        generatorId = "walk",
        generatorVersion = 1,
        seed = 1L,
        levelIndex = 0,
        initialState = WalkState(start, target, steps, Outcome.RUNNING),
        witness = emptyList(),
    )

    fun controller(level: GameLevel<WalkState, WalkAction>): WalkController =
        WalkController(level, level.initialState)

    /** Successors are the two moves, in stable order, when they are accepted. */
    val space = LevelSearchSpace<WalkState, WalkAction> { state ->
        // A fresh controller per action: dispatch mutates, so sharing one across the
        // two candidate actions would compute the second from the first's result.
        listOf(WalkAction.Left, WalkAction.Right).mapNotNull { action ->
            val game = WalkController(
                GameLevel("walk", 1, "walk", 1, 1L, 0, state, emptyList()),
                state,
            )
            val result = game.dispatch(action)
            if (result.accepted) GameWitnessStep.Action(action) to result.state else null
        }
    }

    /** Greedy policy: always step toward the target. */
    fun greedyStep(state: WalkState): GameWitnessStep<WalkAction>? =
        if (state.position < state.target) {
            GameWitnessStep.Action(WalkAction.Right)
        } else {
            GameWitnessStep.Action(WalkAction.Left)
        }
}