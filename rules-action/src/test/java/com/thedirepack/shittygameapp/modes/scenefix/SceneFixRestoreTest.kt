package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneFixRestoreTest {

    @Test
    fun `restored mid-game state preserves progress and future behavior`() {
        val original = SceneFixFixtures.controller()
        original.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))
        original.dispatch(SceneFixAction.ApplyTool("pencil-red", "elsewhere"))
        val snapshot = original.state

        val restored = SceneFixMode().create(original.level, snapshot)

        assertEquals(snapshot, restored.state)
        assertEquals(listOf("fix-draw"), restored.state.completedFixIds)
        assertEquals(1, restored.state.mistakes)

        // Finish the scene on the restored controller.
        assertTrue(restored.dispatch(SceneFixAction.ApplyTool("eraser", "marks")).accepted)
        val won = restored.dispatch(SceneFixAction.ApplyTool("place-cup", "shelf"))
        assertEquals(Outcome.WON, won.state.outcome)
        assertEquals(listOf("fix-draw", "fix-erase", "fix-place"), won.state.completedFixIds)
    }

    @Test
    fun `restored state continues identically to an uninterrupted run`() {
        val uninterrupted = SceneFixFixtures.controller()
        val a = uninterrupted.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))
        val mid = a.state

        val fromSnapshot = SceneFixMode().create(uninterrupted.level, mid)
        val b = fromSnapshot.dispatch(SceneFixAction.ApplyTool("eraser", "marks"))

        assertEquals(
            uninterrupted.dispatch(SceneFixAction.ApplyTool("eraser", "marks")).state,
            b.state,
        )
    }

    @Test
    fun `terminal WON snapshot restores without recomputing the outcome`() {
        val finished = SceneFixFixtures.controller()
        finished.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))
        finished.dispatch(SceneFixAction.ApplyTool("eraser", "marks"))
        finished.dispatch(SceneFixAction.ApplyTool("place-cup", "shelf"))
        val wonState = finished.state
        assertEquals(Outcome.WON, wonState.outcome)

        val restored = SceneFixMode().create(finished.level, wonState)

        assertEquals(Outcome.WON, restored.state.outcome)
        assertEquals(wonState.completedFixIds, restored.state.completedFixIds)
        val dispatch = restored.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact"))
        assertFalse(dispatch.accepted)
        assertEquals("GAME_FINISHED", dispatch.rejectionCode)
        assertSame(wonState, dispatch.state)
        assertTrue(restored.step().changes.isEmpty())
    }

    @Test
    fun `terminal LOST snapshot restores and reset revives the scene`() {
        val lost = SceneFixFixtures.controller(maxMistakes = 1)
        lost.dispatch(SceneFixAction.ApplyTool("pencil-red", "elsewhere"))
        val lostState = lost.state
        assertEquals(Outcome.LOST, lostState.outcome)
        val initial = lost.level.initialState

        val restored = SceneFixMode().create(lost.level, lostState)

        assertEquals(Outcome.LOST, restored.state.outcome)
        val reset = restored.dispatch(SceneFixAction.Reset)
        assertTrue(reset.accepted)
        assertEquals(initial, reset.state)
        assertEquals(Outcome.RUNNING, reset.state.outcome)

        // And the revived scene wins again.
        assertTrue(restored.dispatch(SceneFixAction.ApplyTool("pencil-red", "exact")).accepted)
        assertTrue(restored.dispatch(SceneFixAction.ApplyTool("eraser", "marks")).accepted)
        assertEquals(Outcome.WON, restored.dispatch(SceneFixAction.ApplyTool("place-cup", "shelf")).state.outcome)
    }

    @Test
    fun `change history is preserved verbatim across restore`() {
        val original = SceneFixFixtures.controller()
        original.dispatch(SceneFixAction.ApplyTool("pencil-red", "three"))
        val snapshot = original.state

        val restored = SceneFixMode().create(original.level, snapshot)

        assertEquals(snapshot.history, restored.state.history)
        val change = snapshot.history.last() as SceneFixChange.FixCompleted
        assertEquals(0.6, change.coverage, 0.0)
    }

    @Test
    fun `restore rejects state that does not belong to the level`() {
        val level = SceneFixFixtures.levelOf(SceneFixFixtures.tinyState())
        val foreignWidth = level.initialState.copy(width = level.initialState.width + 1)
        val foreignScene = SceneFixFixtures.tinyState().copy(templateId = "other")

        assertTrue(runCatching { SceneFixController(level, foreignWidth) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { SceneFixController(level, foreignScene) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `generated level restores mid-witness and still wins`() {
        val level = SceneFixGenerator().generate(9, 1)
        val game = SceneFixMode().create(level)
        val first = level.witness.first() as com.thedirepack.shittygameapp.core.GameWitnessStep.Action
        game.dispatch(first.action)
        val snapshot = game.state.outcome

        // A mistake's worth of smudge-free state must restore verbatim.
        val restored = SceneFixMode().create(level, game.state)
        assertEquals(game.state, restored.state)
        assertEquals(Outcome.RUNNING, snapshot)
        for (step in level.witness.drop(1)) {
            val action = step as com.thedirepack.shittygameapp.core.GameWitnessStep.Action
            assertTrue(restored.dispatch(action.action).accepted)
        }
        assertEquals(Outcome.WON, restored.state.outcome)
        assertEquals(0, restored.state.mistakes)
    }
}