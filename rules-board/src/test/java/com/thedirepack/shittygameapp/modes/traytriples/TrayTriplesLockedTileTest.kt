package com.thedirepack.shittygameapp.modes.traytriples

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locked (frozen) tile rules: a locked item refuses taps while [TrayTriplesItem.lockRemaining]
 * is positive, every completed triple thaws locked board items by one, and locked items
 * still occupy their cell and still cover lower layers. The generator caps each lock at
 * the item's own triple index, so the witness replay always finds every lock thawed.
 */
class TrayTriplesLockedTileTest {

    private val generator = TrayTriplesGenerator()
    private val mode = TrayTriplesMode()

    private fun item(
        id: String,
        category: Int,
        cellX: Int,
        cellY: Int,
        layer: Int,
        lock: Int = 0,
    ) = TrayTriplesItem(id = id, category = category, cellX = cellX, cellY = cellY, layer = layer, lockRemaining = lock)

    private fun state(board: List<TrayTriplesItem>, tray: List<TrayTriplesItem> = emptyList()) =
        TrayTriplesState(boardItems = board, tray = tray)

    private fun controller(s: TrayTriplesState) = mode.create(
        com.thedirepack.shittygameapp.core.GameLevel(
            gameId = TrayTriplesGenerator.GAME_ID,
            rulesVersion = TrayTriplesMode.RULES_VERSION,
            generatorId = TrayTriplesGenerator.GAME_ID,
            generatorVersion = 1,
            seed = 1L,
            levelIndex = 0,
            initialState = s,
            witness = emptyList(),
        ),
    )

    @Test
    fun `a locked item refuses taps until thawed`() {
        val locked = item("locked", 1, 0, 0, layer = 0, lock = 1)
        val free = item("free", 2, 1, 0, layer = 0)
        val game = controller(state(listOf(locked, free)))
        val result = game.dispatch(TrayTriplesAction.Tap("locked"))
        assertFalse(result.accepted)
        assertEquals(TrayTriplesRejection.ITEM_LOCKED.name, result.rejectionCode)
        assertEquals(2, result.state.boardItems.size)
        assertEquals(emptyList<String>(), result.state.tray.map { it.id })
    }

    @Test
    fun `a completed triple thaws locked board items`() {
        val locked = item("locked", 1, 0, 0, layer = 0, lock = 2)
        val tray = listOf(
            item("t1", 1, -1, -1, layer = 0),
            item("t2", 1, -1, -1, layer = 0),
        )
        val completing = item("t3", 1, 1, 0, layer = 0)
        val game = controller(state(listOf(locked, completing), tray))
        val result = game.dispatch(TrayTriplesAction.Tap("t3"))
        assertTrue(result.accepted)
        assertEquals("the triple cleared", emptyList<String>(), result.state.tray.map { it.id })
        assertEquals(1, result.state.boardItems.single { it.id == "locked" }.lockRemaining)
    }

    @Test
    fun `a locked item stays tappable-visible but blocks lower layers only by layer`() {
        val lockedTop = item("top", 1, 0, 0, layer = 1, lock = 1)
        val under = item("under", 2, 0, 0, layer = 0)
        val game = controller(state(listOf(lockedTop, under)))
        val covered = game.dispatch(TrayTriplesAction.Tap("under"))
        assertFalse(covered.accepted)
        assertEquals(TrayTriplesRejection.ITEM_NOT_EXPOSED.name, covered.rejectionCode)
        val lockedTap = game.dispatch(TrayTriplesAction.Tap("top"))
        assertFalse(lockedTap.accepted)
        assertEquals(TrayTriplesRejection.ITEM_LOCKED.name, lockedTap.rejectionCode)
    }

    @Test
    fun `locks are capped at the item's own triple index so the witness wins`() {
        for (levelIndex in listOf(TrayTriplesGenerator.LOCK_START, TrayTriplesGenerator.LOCK_START + 3, 12)) {
            for (seed in listOf(1L, 2L, 3L)) {
                val level = generator.generate(seed, levelIndex)
                val board = level.initialState.boardItems
                assertTrue("level $levelIndex has locked items", board.any { it.isLocked })
                assertTrue(
                    "locks stay within the cap",
                    board.all { it.lockRemaining <= TrayTriplesGenerator.MAX_LOCK },
                )
                val controller = mode.create(level)
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> {
                            val result = controller.dispatch(step.action)
                            assertTrue(
                                "witness tap rejected: ${result.rejectionCode} " +
                                    "(seed=$seed level=$levelIndex)",
                                result.accepted,
                            )
                        }
                        GameWitnessStep.Work -> controller.step()
                    }
                }
                assertEquals(
                    "witness wins with locks (seed=$seed level=$levelIndex)",
                    Outcome.WON,
                    controller.state.outcome,
                )
            }
        }
    }

    @Test
    fun `early levels carry no locks`() {
        for (levelIndex in 0 until TrayTriplesGenerator.LOCK_START) {
            val level = generator.generate(9L, levelIndex)
            assertTrue(level.initialState.boardItems.none { it.isLocked })
        }
    }
}