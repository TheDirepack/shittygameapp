package com.thedirepack.shittygameapp.core

/**
 * Ant Art runtime. Immutable snapshots: every accessor returns a [GameState] value;
 * internal mutation happens on private state only.
 *
 * Rejection order for [dispatch]: GAME_FINISHED (terminal outcome) → SLOTS_FULL →
 * SOURCE_INACCESSIBLE. Rejections never change state. An accepted dispatch moves the
 * first queued source into an active job in one step, so a source exists in exactly
 * one place.
 *
 * Outcome is re-evaluated after every accepted dispatch and every step. A restored
 * state ([AntArtGame] with [GameState]) is taken exactly as given — its outcome is
 * preserved, not recomputed, so restore cannot diverge from the original run.
 *
 * Win requires an empty target, no queued sources, and no active jobs, and takes
 * precedence over loss within the same step. Loss requires no win, no legal dispatch,
 * and no active job that can currently work.
 *
 * [physicsMode] selects target selection and stall detection (see
 * [AntArtPhysicsMode]): CLASSIC_TOP_DOWN (default) keeps the original row-major
 * exposure behavior, PERIMETER_BOTTOM_UP makes ants eat from the outer edge inward
 * with bottom-up target scans. In PERIMETER_BOTTOM_UP, [runtimePhysics] (when given)
 * settles the grid after every step that removed at least one pixel. Both parameters
 * default so the one- and two-argument call sites behave exactly as before.
 */
class AntArtGame(
    val levelSpec: LevelSpec,
    restoredState: GameState? = null,
    val physicsMode: AntArtPhysicsMode = AntArtPhysicsMode.CLASSIC_TOP_DOWN,
    val runtimePhysics: GridPhysics? = null,
) : AntArtController {
    override val level: LevelSpec
        get() = levelSpec

    private var currentState: GameState

    override val state: GameState
        get() = currentState

    init {
        currentState = if (restoredState == null) {
            levelSpec.initialState
        } else {
            require(
                restoredState.target.width == levelSpec.fullArt.width &&
                    restoredState.target.height == levelSpec.fullArt.height,
            ) { "restored target dimensions must match the level art" }
            restoredState
        }
    }

    override fun dispatch(sourceId: String): ActionResult {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) {
            return ActionResult(accepted = false, state = s, rejectionReason = RejectionReason.GAME_FINISHED)
        }
        if (s.activeJobs.size >= s.maxActiveSlots) {
            return ActionResult(accepted = false, state = s, rejectionReason = RejectionReason.SLOTS_FULL)
        }
        val candidate = s.queuedSources.firstOrNull { it.id == sourceId }
        val laneFront = candidate?.let { c -> s.queuedSources.firstOrNull { it.lane == c.lane } }
        if (candidate == null || laneFront == null || laneFront.id != candidate.id) {
            return ActionResult(accepted = false, state = s, rejectionReason = RejectionReason.SOURCE_INACCESSIBLE)
        }
        val job = ActiveJob(sourceId = candidate.id, color = candidate.color, remainingQuota = candidate.quota)
        val moved = GameState(
            target = s.target,
            queuedSources = s.queuedSources.filterNot { it.id == candidate.id },
            activeJobs = s.activeJobs + job,
            maxActiveSlots = s.maxActiveSlots,
        )
        currentState = moved.copy(outcome = OutcomeEvaluator.evaluate(moved, physicsMode))
        return ActionResult(accepted = true, state = currentState, rejectionReason = null)
    }

    override fun step(): StepResult {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return StepResult(s, emptyList())
        val result = StepResolver.resolve(s, physicsMode, runtimePhysics)
        currentState = result.state
        return result
    }
}
