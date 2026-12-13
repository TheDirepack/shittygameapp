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
 */
class AntArtGame : AntArtController {
    override val level: LevelSpec
    private var currentState: GameState

    override val state: GameState
        get() = currentState

    constructor(levelSpec: LevelSpec) {
        level = levelSpec
        currentState = levelSpec.initialState
    }

    constructor(levelSpec: LevelSpec, restoredState: GameState) {
        require(
            restoredState.target.width == levelSpec.fullArt.width &&
                restoredState.target.height == levelSpec.fullArt.height,
        ) { "restored target dimensions must match the level art" }
        level = levelSpec
        currentState = restoredState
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
        currentState = moved.copy(outcome = OutcomeEvaluator.evaluate(moved))
        return ActionResult(accepted = true, state = currentState, rejectionReason = null)
    }

    override fun step(): StepResult {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return StepResult(s, emptyList())
        val result = StepResolver.resolve(s)
        currentState = result.state
        return result
    }
}
