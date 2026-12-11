package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeDropRejectedChangesTest {
    @Test
    fun `rejected action does not repeat previous action changes`() {
        val controller = mergeDropController(listOf(2, 0, 0, 0) + List(12) { 0 })
        assertTrue(controller.dispatch(MergeDropAction.Slide(DropDirection.RIGHT)).accepted)
        val before = controller.state
        val rejected = controller.dispatch(MergeDropAction.Undo)
        assertTrue(rejected.accepted)
        val stateAfterUndo = controller.state
        assertFalse(controller.dispatch(MergeDropAction.Undo).accepted)
        assertEquals(stateAfterUndo, controller.state)
        assertEquals(emptyList<MergeDropChange>(), controller.lastChanges)
        assertTrue(before != stateAfterUndo)
    }
}
