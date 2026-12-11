package com.thedirepack.shittygameapp.modes.traytriples

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TrayTriplesRulesTest {

    private fun item(id: String, category: Int, x: Int, y: Int, layer: Int) =
        TrayTriplesItem(id, category, x, y, layer)

    private fun levelOf(
        items: List<TrayTriplesItem>,
        tray: List<TrayTriplesItem> = emptyList(),
        outcome: Outcome = Outcome.RUNNING,
    ): GameLevel<TrayTriplesState, TrayTriplesAction> {
        val state = TrayTriplesState(boardItems = items, tray = tray, outcome = outcome)
        return GameLevel(
            gameId = "tray_triples",
            rulesVersion = 1,
            generatorId = "tray_triples",
            generatorVersion = 1,
            seed = 42L,
            levelIndex = 0,
            initialState = state.copy(outcome = Outcome.RUNNING),
            witness = emptyList(),
        )
    }

    private fun controllerOf(
        items: List<TrayTriplesItem>,
        tray: List<TrayTriplesItem> = emptyList(),
        outcome: Outcome = Outcome.RUNNING,
    ) = TrayTriplesMode().create(
        levelOf(items, tray, outcome),
        TrayTriplesState(boardItems = items, tray = tray, outcome = outcome),
    )

    @Test
    fun `tapping an exposed item moves it to the tray`() {
        val c = controllerOf(listOf(item("a", 1, 0, 0, 0)))
        val result = c.dispatch(TrayTriplesAction.Tap("a"))
        assertTrue(result.accepted)
        assertEquals(emptyList<TrayTriplesItem>(), result.state.boardItems)
        assertEquals(listOf("a"), result.state.tray.map { it.id })
    }

    @Test
    fun `covered item is rejected and state is unchanged`() {
        val top = item("top", 1, 2, 2, 1)
        val bottom = item("bottom", 2, 2, 2, 0)
        val c = controllerOf(listOf(bottom, top))
        val before = c.state
        val result = c.dispatch(TrayTriplesAction.Tap("bottom"))
        assertFalse(result.accepted)
        assertEquals(TrayTriplesRejection.ITEM_NOT_EXPOSED.name, result.rejectionCode)
        assertEquals(before, result.state)
        assertEquals(before, c.state)
    }

    @Test
    fun `only the top of each cell stack is exposed`() {
        val exposed = TrayTriplesRules.exposedIds(
            listOf(
                item("a", 1, 0, 0, 0),
                item("b", 2, 0, 0, 1),
                item("c", 3, 1, 0, 0),
            ),
        )
        assertEquals(setOf("b", "c"), exposed)
    }

    @Test
    fun `items in different cells do not cover each other`() {
        val c = controllerOf(listOf(item("a", 1, 0, 0, 0), item("b", 2, 1, 0, 0)))
        assertTrue(c.dispatch(TrayTriplesAction.Tap("a")).accepted)
        assertTrue(c.dispatch(TrayTriplesAction.Tap("b")).accepted)
    }

    @Test
    fun `tapping an unknown item is rejected without mutation`() {
        val c = controllerOf(listOf(item("a", 1, 0, 0, 0)))
        val before = c.state
        val result = c.dispatch(TrayTriplesAction.Tap("nope"))
        assertFalse(result.accepted)
        assertEquals(TrayTriplesRejection.ITEM_NOT_FOUND.name, result.rejectionCode)
        assertEquals(before, result.state)
    }

    @Test
    fun `terminal states reject with GAME_FINISHED before any other check`() {
        for (outcome in listOf(Outcome.WON, Outcome.LOST)) {
            val c = controllerOf(listOf(item("a", 1, 0, 0, 0)), outcome = outcome)
            val before = c.state
            // Unknown id: GAME_FINISHED takes precedence over ITEM_NOT_FOUND.
            val result = c.dispatch(TrayTriplesAction.Tap("nope"))
            assertFalse(result.accepted)
            assertEquals(TrayTriplesRejection.GAME_FINISHED.name, result.rejectionCode)
            assertEquals(before, result.state)
            assertEquals(outcome, c.state.outcome)
        }
    }

    @Test
    fun `third matching item clears the triple atomically`() {
        val items = listOf(
            item("a", 1, 0, 0, 0),
            item("b", 1, 1, 0, 0),
            item("c", 1, 2, 0, 0),
            item("d", 2, 3, 0, 0),
        )
        val c = controllerOf(items)
        c.dispatch(TrayTriplesAction.Tap("a"))
        c.dispatch(TrayTriplesAction.Tap("b"))
        assertEquals(listOf("a", "b"), c.state.tray.map { it.id })
        val third = c.dispatch(TrayTriplesAction.Tap("c"))
        assertTrue(third.accepted)
        assertEquals(emptyList<TrayTriplesItem>(), c.state.tray)
        assertEquals(listOf("d"), c.state.boardItems.map { it.id })
        assertEquals(Outcome.RUNNING, c.state.outcome)
    }

    @Test
    fun `last tray slot completing a triple does not lose`() {
        val tray = listOf(
            item("t1", 1, 9, 9, 0), item("t2", 1, 8, 9, 0),
            item("t3", 2, 9, 8, 0), item("t4", 2, 8, 8, 0),
            item("t5", 3, 9, 7, 0), item("t6", 3, 8, 7, 0),
        )
        val board = listOf(item("a", 1, 0, 0, 0), item("d", 4, 1, 0, 0))
        val c = controllerOf(board, tray)
        val result = c.dispatch(TrayTriplesAction.Tap("a"))
        assertTrue(result.accepted)
        // Tray momentarily holds 7 items but the triple clears in the same dispatch.
        assertEquals(listOf("t3", "t4", "t5", "t6"), c.state.tray.map { it.id })
        assertEquals(Outcome.RUNNING, c.state.outcome)
    }

    @Test
    fun `two pending pairs both resolve across consecutive taps`() {
        val tray = listOf(
            item("a1", 1, 9, 9, 0), item("a2", 1, 8, 9, 0),
            item("b1", 2, 9, 8, 0), item("b2", 2, 8, 8, 0),
        )
        val board = listOf(
            item("a3", 1, 0, 0, 0),
            item("b3", 2, 1, 0, 0),
            item("keep", 3, 2, 0, 0),
        )
        val c = controllerOf(board, tray)
        assertTrue(c.dispatch(TrayTriplesAction.Tap("a3")).accepted)
        assertEquals(listOf("b1", "b2"), c.state.tray.map { it.id })
        assertTrue(c.dispatch(TrayTriplesAction.Tap("b3")).accepted)
        assertEquals(emptyList<TrayTriplesItem>(), c.state.tray)
        assertEquals(listOf("keep"), c.state.boardItems.map { it.id })
        assertEquals(Outcome.RUNNING, c.state.outcome)
    }

    @Test
    fun `filling the seventh tray slot without a triple loses`() {
        val tray = listOf(
            item("t1", 1, 9, 9, 0), item("t2", 2, 8, 9, 0), item("t3", 3, 9, 8, 0),
            item("t4", 4, 8, 8, 0), item("t5", 5, 9, 7, 0), item("t6", 6, 8, 7, 0),
        )
        // Seven distinct categories in the tray after the tap -> overflow, no triple.
        val board = listOf(item("g", 7, 0, 0, 0))
        val c = controllerOf(board, tray)
        val result = c.dispatch(TrayTriplesAction.Tap("g"))
        assertTrue(result.accepted)
        assertEquals(7, c.state.tray.size)
        assertEquals(Outcome.LOST, c.state.outcome)
        assertFalse(c.dispatch(TrayTriplesAction.Tap("g")).accepted)
    }

    @Test
    fun `board empty with non-empty tray loses, not wins`() {
        val c = controllerOf(items = listOf(item("b", 2, 0, 0, 0)), tray = listOf(item("a", 1, 9, 9, 0)))
        val result = c.dispatch(TrayTriplesAction.Tap("b"))
        assertTrue(result.accepted)
        assertTrue(c.state.boardItems.isEmpty())
        assertEquals(Outcome.LOST, c.state.outcome)
    }

    @Test
    fun `win requires both board and tray empty`() {
        val items = listOf(
            item("a", 1, 0, 0, 0),
            item("b", 1, 1, 0, 0),
            item("c", 1, 2, 0, 0),
        )
        val c = controllerOf(items)
        c.dispatch(TrayTriplesAction.Tap("a"))
        c.dispatch(TrayTriplesAction.Tap("b"))
        assertEquals(Outcome.RUNNING, c.state.outcome)
        c.dispatch(TrayTriplesAction.Tap("c"))
        assertEquals(Outcome.WON, c.state.outcome)
        assertTrue(c.state.boardItems.isEmpty())
        assertTrue(c.state.tray.isEmpty())
    }

    @Test
    fun `hidden items reveal in stacking order`() {
        val items = listOf(
            item("deep", 1, 0, 0, 0),
            item("mid", 1, 0, 0, 1),
            item("top", 2, 0, 0, 2),
        )
        val c = controllerOf(items)
        assertEquals(
            TrayTriplesRejection.ITEM_NOT_EXPOSED.name,
            c.dispatch(TrayTriplesAction.Tap("deep")).rejectionCode,
        )
        assertEquals(
            TrayTriplesRejection.ITEM_NOT_EXPOSED.name,
            c.dispatch(TrayTriplesAction.Tap("mid")).rejectionCode,
        )
        assertTrue(c.dispatch(TrayTriplesAction.Tap("top")).accepted)
        assertTrue(c.dispatch(TrayTriplesAction.Tap("mid")).accepted)
        assertTrue(c.dispatch(TrayTriplesAction.Tap("deep")).accepted)
    }

    @Test
    fun `rejected dispatch returns an equal state object`() {
        val c = controllerOf(listOf(item("a", 1, 0, 0, 0)))
        val before = c.state
        val rejected = c.dispatch(TrayTriplesAction.Tap("ghost"))
        assertSame(before, rejected.state)
    }

    @Test
    fun `step is a documented no-op`() {
        val c = controllerOf(listOf(item("a", 1, 0, 0, 0)))
        val before = c.state
        val result = c.step()
        assertEquals(before, result.state)
        assertTrue(result.changes.isEmpty())
    }

    @Test
    fun `tap after terminal outcome does not mutate even with a winnable board`() {
        val c = controllerOf(
            items = listOf(item("a", 1, 0, 0, 0)),
            outcome = Outcome.LOST,
        )
        val before = c.state
        val result = c.dispatch(TrayTriplesAction.Tap("a"))
        assertFalse(result.accepted)
        assertEquals(before, c.state)
    }

    @Test
    fun `rejection after tray overflow still leaves terminal state untouched`() {
        val tray = (1..6).map { i -> item("t$i", i, 8, 8, 0) }
        val c = controllerOf(listOf(item("g", 7, 0, 0, 0)), tray)
        c.dispatch(TrayTriplesAction.Tap("g"))
        assertEquals(Outcome.LOST, c.state.outcome)
        val before = c.state
        assertFalse(c.dispatch(TrayTriplesAction.Tap("g")).accepted)
        assertEquals(before, c.state)
    }
}
