package com.thedirepack.shittygameapp.modes.blockexit

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockExitGeneratorTest {

    private val generator = BlockExitGenerator()

    private fun replay(
        level: GameLevel<BlockExitState, BlockExitAction>,
    ): GameController<BlockExitState, BlockExitAction, BlockExitChange> {
        val controller = BlockExitMode().create(level, null)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue(
                        "witness action ${step.action} rejected with ${result.rejectionCode} " +
                            "for seed=${level.seed} levelIndex=${level.levelIndex}",
                        result.accepted,
                    )
                }
                GameWitnessStep.Work -> Unit
            }
        }
        return controller
    }

    private fun assertLevelInvariants(level: GameLevel<BlockExitState, BlockExitAction>) {
        val state = level.initialState
        assertEquals("block_exit", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("block_exit", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(Outcome.RUNNING, state.outcome)
        assertEquals(6 + minOf(2, level.levelIndex / 3), state.width)
        assertEquals(state.width, state.height)
        assertTrue("a level must be solvable by construction", state.requiredRemaining >= 1)
        assertTrue(state.undoStack.isEmpty())
        assertTrue(state.pendingChanges.isEmpty())

        // Blockers use the reserved color and are never required.
        for (blocker in state.pieces.filter { !it.required }) {
            assertEquals(BlockExitPiece.BLOCKER_COLOR, blocker.color)
        }
        // No blocker may share a color with any exit, so no blocker can ever leave.
        for (exit in state.exits) {
            assertTrue(
                "exits must never carry the blocker color",
                exit.color != BlockExitPiece.BLOCKER_COLOR,
            )
        }

        val required = state.pieces.filter { it.required }
        val witnessActions = level.witness.map { (it as GameWitnessStep.Action<BlockExitAction>).action }
        assertEquals(
            "the witness moves every required piece exactly once",
            required.map { it.id }.sorted(),
            witnessActions.map { (it as BlockExitAction.Slide).pieceId }.sorted(),
        )
        assertTrue("the witness never saves undo history", level.witness.all { it is GameWitnessStep.Action })
        assertTrue(level.witness.isNotEmpty())
        for (action in witnessActions) {
            assertTrue(action is BlockExitAction.Slide)
            val slide = action as BlockExitAction.Slide
            assertTrue("distance must be >= 1", slide.distance >= 1)
            val piece = state.pieces.first { it.id == slide.pieceId }
            assertTrue("only required pieces may use the witness", piece.required)
            // Every witnessed slide is aligned with a matching door on a side the piece can reach.
            val lines = piece.cells.map { if (slide.direction == Direction.LEFT || slide.direction == Direction.RIGHT) it.row else it.column }.distinct()
            assertEquals("a witnessed piece must be a straight bar along its exit side", 1, lines.size)
            assertTrue(
                "the witness needs an exit matching the piece color on the target side",
                state.exits.any { it.side == slide.direction && it.index == lines.single() && it.color == piece.color },
            )
        }
    }

    @Test
    fun `hundred seeded levels replay their witnesses to a win`() {
        for (seed in 0L until 100L) {
            for (levelIndex in 0..4) {
                val level = generator.generate(seed, levelIndex)
                assertLevelInvariants(level)
                val controller = replay(level)
                assertEquals("seed=$seed levelIndex=$levelIndex", Outcome.WON, controller.state.outcome)
            }
        }
    }

    @Test
    fun `a witnessed solution leaves only the blockers on the board`() {
        for (seed in 0L until 40L) {
            val level = generator.generate(seed, 2)
            val blockers = level.initialState.pieces.filter { !it.required }
            val controller = replay(level)
            assertEquals(blockers, controller.state.pieces)
            assertTrue(blockers.isNotEmpty())
        }
    }

    @Test
    fun `same seed and levelIndex produce identical levels`() {
        val a = generator.generate(seed = 5L, levelIndex = 3)
        val b = generator.generate(seed = 5L, levelIndex = 3)
        assertEquals(a.initialState, b.initialState)
        assertEquals(a.witness, b.witness)
        assertEquals(a, b)
    }

    @Test
    fun `different seeds produce different boards`() {
        val boards = (0L until 20L).map { generator.generate(it, 1).initialState }.toSet()
        assertEquals(20, boards.size)
    }

    @Test
    fun `negative levelIndex is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, -1) }
    }
}
