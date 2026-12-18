package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Frozen (iced) arrow rules: a tap cracks one ice layer and leaves the arrow on the
 * board; the arrow is only removable once the ice is gone. Ice never removes or
 * unblocks an arrow, so a frozen arrow still occupies its cells and still blocks
 * other arrows' sweeps.
 */
class ArrowEscapeFrozenArrowTest {

    private fun arrow(
        id: String,
        direction: ArrowEscapeDirection,
        vararg cells: GridPosition,
        ice: Int = 0,
    ) = ArrowEscapeArrow.of(id, direction, cells.toList()).copy(iceRemaining = ice)

    private fun level(
        initial: ArrowEscapeState,
        witness: List<GameWitnessStep<ArrowEscapeAction>> = emptyList(),
    ): GameLevel<ArrowEscapeState, ArrowEscapeAction> = GameLevel(
        gameId = ArrowEscapeMode.ID,
        rulesVersion = ArrowEscapeMode.rulesVersion,
        generatorId = ArrowEscapeMode.ID,
        generatorVersion = 1,
        seed = 7L,
        levelIndex = 0,
        initialState = initial,
        witness = witness,
    )

    /** Replays the witness through the real controller and returns the final outcome. */
    private fun replayToOutcome(level: GameLevel<ArrowEscapeState, ArrowEscapeAction>): Outcome {
        var game: GameController<ArrowEscapeState, ArrowEscapeAction, ArrowEscapeChange> =
            ArrowEscapeMode.create(level, null)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = game.dispatch(step.action)
                    assertTrue("witness action ${step.action} rejected: ${result.rejectionCode}", result.accepted)
                    game = ArrowEscapeMode.create(level, result.state)
                }
                GameWitnessStep.Work -> game.step()
            }
        }
        return game.state.outcome
    }

    private fun board(vararg arrows: ArrowEscapeArrow, width: Int = 6, height: Int = 6) =
        ArrowEscapeState(width = width, height = height, arrows = arrows.toList())

    @Test
    fun `a tap on a frozen arrow cracks one layer and keeps the arrow`() {
        val state = board(arrow("a", ArrowEscapeDirection.UP, GridPosition(2, 2), ice = 2))
        val game = ArrowEscapeMode.create(level(state), null)
        val result = game.dispatch(ArrowEscapeAction.Tap("a"))
        assertTrue("a cracking tap is accepted", result.accepted)
        val remaining = result.state.arrow("a")
        assertEquals(1, remaining?.iceRemaining)
        assertTrue(remaining?.isFrozen == true)
        assertEquals(Outcome.RUNNING, result.state.outcome)
        assertEquals(emptyList<String>(), result.state.removals)
        assertEquals(listOf("a"), result.state.arrows.map { it.id })
    }

    @Test
    fun `the final tap removes a thawed arrow and wins`() {
        val state = board(arrow("a", ArrowEscapeDirection.UP, GridPosition(2, 2), ice = 1))
        val game = ArrowEscapeMode.create(level(state), null)
        assertTrue(game.dispatch(ArrowEscapeAction.Tap("a")).accepted)
        val removed = game.dispatch(ArrowEscapeAction.Tap("a"))
        assertTrue(removed.accepted)
        assertTrue(removed.state.arrows.isEmpty())
        assertEquals(Outcome.WON, removed.state.outcome)
        assertEquals(listOf("a"), removed.state.removals)
    }

    @Test
    fun `a frozen arrow still occupies its cells and blocks another sweep`() {
        val frozen = arrow("frozen", ArrowEscapeDirection.DOWN, GridPosition(1, 1), ice = 3)
        val blocked = arrow("other", ArrowEscapeDirection.UP, GridPosition(2, 1))
        val state = board(frozen, blocked)
        val game = ArrowEscapeMode.create(level(state), null)

        assertTrue(game.dispatch(ArrowEscapeAction.Tap("frozen")).accepted)
        val blockedResult = game.dispatch(ArrowEscapeAction.Tap("other"))
        assertFalse("a sweep through a frozen arrow's cell is refused", blockedResult.accepted)
        assertEquals(ArrowEscapeRejection.SWEEP_BLOCKED.code, blockedResult.rejectionCode)
        assertEquals(2, blockedResult.state.arrows.size)
    }

    @Test
    fun `ice changes are drained as a batch and never mutate the board`() {
        val state = board(arrow("a", ArrowEscapeDirection.UP, GridPosition(2, 2), ice = 2))
        val game = ArrowEscapeMode.create(level(state), null)
        game.dispatch(ArrowEscapeAction.Tap("a"))
        val changes = game.step().changes
        assertEquals(listOf(ArrowEscapeChange.IceCracked("a", 1)), changes)
        assertEquals(1, game.state.arrow("a")?.iceRemaining)
    }

    @Test
    fun `the generator freezes early arrows and their witness replays`() {
        val config = ArrowEscapeLevelConfig.forLevel(ArrowEscapeLevelConfig.ICE_START)
        assertTrue("ice levels freeze arrows", config.icePerArrow > 0)
        assertTrue("ice levels freeze at least one arrow", config.maxIcedArrows > 0)

        val generator = ArrowEscapeGenerator()
        val level = generator.generate(11L, ArrowEscapeLevelConfig.ICE_START)
        val frozen = level.initialState.arrows.count { it.isFrozen }
        assertTrue("level has frozen arrows", frozen > 0)
        assertTrue("freeze count matches config", frozen <= config.maxIcedArrows)
        level.initialState.arrows.forEach { arrow ->
            if (arrow.isFrozen) assertEquals(config.icePerArrow, arrow.iceRemaining)
        }

        val report = replayToOutcome(level)
        assertEquals("frozen-arrow witness replays to a win", Outcome.WON, report)
    }

    @Test
    fun `witness taps equal ice layers plus one removal per arrow`() {
        val generator = ArrowEscapeGenerator()
        for (levelIndex in listOf(0, ArrowEscapeLevelConfig.ICE_START, ArrowEscapeLevelConfig.ICE_START + 4)) {
            val level = generator.generate(5L, levelIndex)
            val expected = level.initialState.arrows.sumOf { it.iceRemaining + 1 }
            assertEquals("level $levelIndex witness tap count", expected, level.witness.size)
            val frozenTaps = level.witness.size - level.initialState.arrows.size
            val ice = level.initialState.arrows.sumOf { it.iceRemaining }
            assertEquals("level $levelIndex ice taps", ice, frozenTaps)
        }
    }

    @Test
    fun `early levels carry no ice`() {
        val config = ArrowEscapeLevelConfig.forLevel(ArrowEscapeLevelConfig.ICE_START - 1)
        assertEquals(0, config.icePerArrow)
        assertEquals(0, config.maxIcedArrows)
        val level = ArrowEscapeGenerator().generate(3L, ArrowEscapeLevelConfig.ICE_START - 1)
        assertTrue(level.initialState.arrows.none { it.isFrozen })
    }
}