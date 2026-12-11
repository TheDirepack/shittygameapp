package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.Outcome

/** Rejection codes returned by [SceneFixController.dispatch]. */
object SceneFixRejection {
    const val GAME_FINISHED = "GAME_FINISHED"
    const val UNKNOWN_TOOL = "UNKNOWN_TOOL"
    const val UNKNOWN_REGION = "UNKNOWN_REGION"
}

/**
 * Controller for scene_fix.
 *
 * Rejection order for [dispatch]: `GAME_FINISHED` (terminal outcome) → `UNKNOWN_TOOL` →
 * `UNKNOWN_REGION`. Rejections never mutate state. [SceneFixAction.Reset] is a meta action
 * and is accepted even from terminal states; it restores the level's initial state exactly.
 *
 * A known tool applied to a known region either completes the best-matching unsatisfied
 * fix (see [SceneFixRecognition.bestMatch]) or counts as a mistake. Mistakes are accepted
 * actions: they append a smudge and, when [SceneFixState.maxMistakes] is reached, end the
 * game in [Outcome.LOST]. Re-applying a tool to completing an already-completed fix matches
 * nothing and therefore counts as a mistake.
 *
 * Outcome changes are explicit in [SceneFixState.history] as [SceneFixChange.OutcomeChanged]
 * records. Win takes precedence over loss within a transition.
 *
 * [step] is a documented no-op: scene_fix is fully discrete and has no automatic work, so
 * it returns the current state and an empty change list.
 */
class SceneFixController(
    override val level: GameLevel<SceneFixState, SceneFixAction>,
    restoredState: SceneFixState? = null,
) : GameController<SceneFixState, SceneFixAction, SceneFixChange> {

    private var current: SceneFixState

    override val state: SceneFixState
        get() = current

    init {
        if (restoredState == null) {
            current = level.initialState
        } else {
            val initial = level.initialState
            require(
                restoredState.templateId == initial.templateId &&
                    restoredState.width == initial.width &&
                    restoredState.height == initial.height &&
                    restoredState.tools == initial.tools &&
                    restoredState.regions == initial.regions &&
                    restoredState.fixes == initial.fixes &&
                    restoredState.maxMistakes == initial.maxMistakes,
            ) { "restored state does not belong to this level" }
            // The restored outcome is preserved verbatim; it is never recomputed.
            current = restoredState
        }
    }

    override fun dispatch(action: SceneFixAction): GameActionResult<SceneFixState> =
        when (action) {
            SceneFixAction.Reset -> {
                // Accepted even from terminal states; restores the pristine scene exactly.
                current = level.initialState
                GameActionResult(accepted = true, state = current, rejectionCode = null)
            }

            is SceneFixAction.ApplyTool -> dispatchApply(action)
        }

    private fun dispatchApply(action: SceneFixAction.ApplyTool): GameActionResult<SceneFixState> {
        val s = current
        if (s.outcome != Outcome.RUNNING) {
            return reject(s, SceneFixRejection.GAME_FINISHED)
        }
        val tool = s.toolById(action.toolId) ?: return reject(s, SceneFixRejection.UNKNOWN_TOOL)
        val region = s.regionById(action.regionId) ?: return reject(s, SceneFixRejection.UNKNOWN_REGION)

        val match = SceneFixRecognition.bestMatch(s, tool.id, region)
        return if (match != null) {
            val (fix, coverage) = match
            val changes = mutableListOf<SceneFixChange>(
                SceneFixChange.FixCompleted(fix.id, tool.id, region.id, coverage),
            )
            val completed = s.completedFixIds + fix.id
            val outcome = SceneFixOutcomeEvaluator.evaluate(completed.size, s.fixes.size, s.mistakes, s.maxMistakes)
            if (outcome != s.outcome) {
                changes += SceneFixChange.OutcomeChanged(s.outcome, outcome)
            }
            current = s.copy(
                completedFixIds = completed,
                outcome = outcome,
                history = s.history + changes,
            )
            GameActionResult(accepted = true, state = current, rejectionCode = null)
        } else {
            val mistakes = s.mistakes + 1
            val changes = mutableListOf<SceneFixChange>(
                SceneFixChange.MistakeMade(tool.id, region.id, mistakes, s.maxMistakes),
            )
            val outcome = SceneFixOutcomeEvaluator.evaluate(s.completedFixIds.size, s.fixes.size, mistakes, s.maxMistakes)
            if (outcome != s.outcome) {
                changes += SceneFixChange.OutcomeChanged(s.outcome, outcome)
            }
            current = s.copy(
                smudges = s.smudges + SceneSmudge(tool.id, region.id),
                mistakes = mistakes,
                outcome = outcome,
                history = s.history + changes,
            )
            GameActionResult(accepted = true, state = current, rejectionCode = null)
        }
    }

    private fun reject(state: SceneFixState, code: String): GameActionResult<SceneFixState> =
        GameActionResult(accepted = false, state = state, rejectionCode = code)

    /** Documented no-op: returns the current state with an empty change list. */
    override fun step(): GameStepResult<SceneFixState, SceneFixChange> =
        GameStepResult(current, emptyList())
}
