package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneFixControllerTest {

    @Test
    fun `applying the intended tool to the intended region completes exactly that fix`() {
        val game = SceneFixFixtures.controller()

        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))

        assertTrue(result.accepted)
        assertEquals(listOf("fix-draw"), result.state.completedFixIds)
        assertEquals(0, result.state.mistakes)
        assertTrue(result.state.smudges.isEmpty())
        assertEquals(Outcome.RUNNING, result.state.outcome)
        val change = result.state.history.last()
        assertEquals(SceneFixChange.FixCompleted("fix-draw", "pencil-red", "exact", 1.0), change)
    }

    @Test
    fun `completing every fix wins and records the outcome change`() {
        val game = SceneFixFixtures.controller()

        game.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))
        game.dispatch(SceneFixAction.ApplyTool("eraser", "marks"))
        val won = game.dispatch(SceneFixAction.ApplyTool("place-cup", "shelf"))

        assertTrue(won.accepted)
        assertEquals(Outcome.WON, won.state.outcome)
        assertEquals(listOf("fix-draw", "fix-erase", "fix-place"), game.state.completedFixIds)
        val history = won.state.history
        assertEquals(4, history.size)
        assertEquals(
            SceneFixChange.OutcomeChanged(Outcome.RUNNING, Outcome.WON),
            history.last(),
        )
    }

    @Test
    fun `terminal win rejects new actions with GAME_FINISHED without mutation`() {
        val game = SceneFixFixtures.controller()
        game.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))
        game.dispatch(SceneFixAction.ApplyTool("eraser", "marks"))
        game.dispatch(SceneFixAction.ApplyTool("place-cup", "shelf"))
        val wonState = game.state

        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))

        assertFalse(result.accepted)
        assertEquals("GAME_FINISHED", result.rejectionCode)
        assertSame(wonState, result.state)
        assertSame(wonState, game.state)
    }

    @Test
    fun `unknown tool is rejected with UNKNOWN_TOOL and leaves state unchanged`() {
        val game = SceneFixFixtures.controller()
        val before = game.state

        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-black", "exact"))

        assertFalse(result.accepted)
        assertEquals("UNKNOWN_TOOL", result.rejectionCode)
        assertSame(before, result.state)
        assertSame(before, game.state)
    }

    @Test
    fun `unknown region is rejected with UNKNOWN_REGION and leaves state unchanged`() {
        val game = SceneFixFixtures.controller()
        val before = game.state

        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-red", "nowhere"))

        assertFalse(result.accepted)
        assertEquals("UNKNOWN_REGION", result.rejectionCode)
        assertSame(before, result.state)
        assertSame(before, game.state)
    }

    @Test
    fun `terminal outcome takes precedence over unknown ids in the rejection order`() {
        val game = SceneFixFixtures.controller(maxMistakes = 1)
        game.dispatch(SceneFixAction.ApplyTool("pencil-red", "elsewhere"))
        val lost = game.state
        assertEquals(Outcome.LOST, lost.outcome)

        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-black", "nowhere"))

        assertFalse(result.accepted)
        assertEquals("GAME_FINISHED", result.rejectionCode)
        assertSame(lost, result.state)
    }

    @Test
    fun `a known tool where nothing matches counts as one mistake and records a smudge`() {
        val game = SceneFixFixtures.controller()

        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-red", "elsewhere"))

        assertTrue(result.accepted)
        assertEquals(1, result.state.mistakes)
        assertEquals(listOf(SceneSmudge("pencil-red", "elsewhere")), result.state.smudges)
        assertTrue(result.state.completedFixIds.isEmpty())
        assertEquals(Outcome.RUNNING, result.state.outcome)
        assertEquals(
            SceneFixChange.MistakeMade("pencil-red", "elsewhere", 1, 3),
            result.state.history.last(),
        )
    }

    @Test
    fun `re-applying a completed fix matches nothing and counts as a mistake`() {
        val game = SceneFixFixtures.controller()
        game.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))
        val afterFix = game.state

        val repeated = game.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))

        assertTrue(repeated.accepted)
        assertEquals(listOf("fix-draw"), repeated.state.completedFixIds)
        assertEquals(1, repeated.state.mistakes)
        assertEquals(afterFix.smudges.size, 0)
        assertEquals(listOf(SceneSmudge("pencil-red", "exact")), repeated.state.smudges)
    }

    @Test
    fun `exhausting maxMistakes loses the game and rejects further actions`() {
        val game = SceneFixFixtures.controller(maxMistakes = 2)
        game.dispatch(SceneFixAction.ApplyTool("pencil-red", "elsewhere"))

        val second = game.dispatch(SceneFixAction.ApplyTool("eraser", "elsewhere"))

        assertTrue(second.accepted)
        assertEquals(Outcome.LOST, second.state.outcome)
        assertEquals(2, second.state.mistakes)
        assertEquals(
            SceneFixChange.OutcomeChanged(Outcome.RUNNING, Outcome.LOST),
            second.state.history.last(),
        )

        val afterLoss = game.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))

        assertFalse(afterLoss.accepted)
        assertEquals("GAME_FINISHED", afterLoss.rejectionCode)
        assertSame(second.state, afterLoss.state)
    }

    @Test
    fun `a decoy tool that no fix requires always produces a mistake`() {
        val game = SceneFixFixtures.controller()
        val level = game.level

        // pencil-blue exists in the tiny scene but no fix requires it.
        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-blue", "exact"))

        assertTrue(result.accepted)
        assertEquals(1, result.state.mistakes)
        assertTrue(result.state.completedFixIds.isEmpty())
        // The still-winnable level: the witness would have fixed everything.
        assertEquals(3, level.initialState.fixes.size)
    }

    @Test
    fun `alternate region meeting the tolerance completes the fix with its actual coverage`() {
        val game = SceneFixFixtures.controller()

        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-red", "three"))

        assertTrue(result.accepted)
        assertEquals(listOf("fix-draw"), result.state.completedFixIds)
        assertEquals(
            SceneFixChange.FixCompleted("fix-draw", "pencil-red", "three", 0.6),
            result.state.history.last(),
        )
    }

    @Test
    fun `region just below the tolerance is rejected into a mistake`() {
        val game = SceneFixFixtures.controller()

        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-red", "two"))

        assertTrue(result.accepted)
        assertTrue(result.state.completedFixIds.isEmpty())
        assertEquals(1, result.state.mistakes)
    }

    @Test
    fun `tolerance of one requires full coverage`() {
        val game = SceneFixFixtures.controller()

        val result = game.dispatch(SceneFixAction.ApplyTool("eraser", "marks_partial"))

        assertTrue(result.accepted)
        assertTrue(result.state.completedFixIds.isEmpty())
        assertEquals(1, result.state.mistakes)
    }

    @Test
    fun `tie between equally covering fixes resolves to the lower fix id`() {
        val state = SceneFixFixtures.tinyState().copy(
            fixes = listOf(
                FixSpec("fix-a", SceneFixKind.DRAW, "pencil-blue", "exact", SceneFixFixtures.drawTarget, 0.5),
                FixSpec("fix-b", SceneFixKind.DRAW, "pencil-blue", "exact", SceneFixFixtures.drawTarget, 0.5),
            ),
            completedFixIds = emptyList(),
        )
        val game = SceneFixFixtures.controller(state = state)

        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-blue", "exact"))

        assertTrue(result.accepted)
        assertEquals(listOf("fix-a"), result.state.completedFixIds)
        assertEquals(0, result.state.mistakes)
    }

    @Test
    fun `equal-scoring fixes pick the strongest coverage first`() {
        val state = SceneFixFixtures.tinyState().copy(
            fixes = listOf(
                FixSpec("fix-wide", SceneFixKind.DRAW, "pencil-red", "exact", SceneFixFixtures.drawTarget, 0.6),
                FixSpec("fix-single", SceneFixKind.DRAW, "pencil-red", "elsewhere", setOf(SceneCell(5, 5)), 1.0),
            ),
        )
        val game = SceneFixFixtures.controller(state = state)

        // Both fixes are resolvable from a region covering only (5,5): fix-single at 1.0.
        val result = game.dispatch(SceneFixAction.ApplyTool("pencil-red", "elsewhere"))

        assertTrue(result.accepted)
        assertEquals(listOf("fix-single"), result.state.completedFixIds)
    }

    @Test
    fun `step is a documented no-op that never mutates state`() {
        val game = SceneFixFixtures.controller()
        game.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))
        val before = game.state

        val stepResult = game.step()

        assertEquals(before, stepResult.state)
        assertTrue(stepResult.changes.isEmpty())
        assertSame(before, game.state)

        // Also a no-op while terminal.
        game.dispatch(SceneFixAction.ApplyTool("eraser", "marks"))
        game.dispatch(SceneFixAction.ApplyTool("place-cup", "shelf"))
        val won = game.state
        val wonStep = game.step()

        assertSame(won, wonStep.state)
        assertTrue(wonStep.changes.isEmpty())
    }

    @Test
    fun `reset is accepted while fresh and returns the pristine state`() {
        val game = SceneFixFixtures.controller()
        val initial = game.state

        val result = game.dispatch(SceneFixAction.Reset)

        assertTrue(result.accepted)
        assertEquals(initial, result.state)
        assertTrue(result.state.history.isEmpty())
    }

    @Test
    fun `reset discards progress and mistakes from mid-game`() {
        val game = SceneFixFixtures.controller()
        val initial = game.state
        game.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))
        game.dispatch(SceneFixAction.ApplyTool("eraser", "elsewhere"))

        val result = game.dispatch(SceneFixAction.Reset)

        assertTrue(result.accepted)
        assertEquals(initial, result.state)
        assertEquals(listOf<String>(), result.state.completedFixIds)
        assertEquals(0, result.state.mistakes)
        assertTrue(result.state.smudges.isEmpty())
    }

    @Test
    fun `reset is accepted from terminal states and the scene is playable again`() {
        val game = SceneFixFixtures.controller(
            witness = listOf(
                GameWitnessStep.Action(SceneFixAction.ApplyTool("pencil-red", "exact")),
                GameWitnessStep.Action(SceneFixAction.ApplyTool("eraser", "marks")),
                GameWitnessStep.Action(SceneFixAction.ApplyTool("place-cup", "shelf")),
            ),
        )
        game.dispatch(SceneFixAction.ApplyTool("pencil-red", "elsewhere"))
        game.dispatch(SceneFixAction.ApplyTool("eraser", "elsewhere"))
        game.dispatch(SceneFixAction.ApplyTool("place-cup", "elsewhere"))
        assertEquals(Outcome.LOST, game.state.outcome)

        val reset = game.dispatch(SceneFixAction.Reset)

        assertTrue(reset.accepted)
        assertEquals(Outcome.RUNNING, reset.state.outcome)

        // The witness wins after the reset through the same controller.
        for (step in game.level.witness) {
            val action = step as GameWitnessStep.Action
            val result = game.dispatch(action.action)
            assertTrue(result.accepted)
        }
        assertEquals(Outcome.WON, game.state.outcome)
    }

    @Test
    fun `win takes precedence over loss in outcome evaluation`() {
        assertEquals(
            Outcome.WON,
            SceneFixOutcomeEvaluator.evaluate(completedFixes = 3, totalFixes = 3, mistakes = 3, maxMistakes = 3),
        )
        assertEquals(
            Outcome.RUNNING,
            SceneFixOutcomeEvaluator.evaluate(completedFixes = 2, totalFixes = 3, mistakes = 2, maxMistakes = 3),
        )
        assertEquals(
            Outcome.LOST,
            SceneFixOutcomeEvaluator.evaluate(completedFixes = 1, totalFixes = 3, mistakes = 3, maxMistakes = 3),
        )
    }

    @Test
    fun `controller requires a matching restored scene`() {
        val game = SceneFixFixtures.controller()
        val foreign = game.level.initialState.copy(width = game.level.initialState.width + 1)

        val error = runCatching { SceneFixController(game.level, foreign) }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }
}