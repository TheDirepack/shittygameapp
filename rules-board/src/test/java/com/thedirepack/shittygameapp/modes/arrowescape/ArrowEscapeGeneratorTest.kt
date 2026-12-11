package com.thedirepack.shittygameapp.modes.arrowescape

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrowEscapeGeneratorTest {

    private fun replayToWin(level: GameLevel<ArrowEscapeState, ArrowEscapeAction>) {
        val controller: GameController<ArrowEscapeState, ArrowEscapeAction, ArrowEscapeChange> =
            ArrowEscapeMode.create(level, null)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue(
                        "witness action must be accepted: seed=${level.seed} levelIndex=${level.levelIndex} action=${step.action} code=${result.rejectionCode}",
                        result.accepted,
                    )
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        assertEquals(Outcome.WON, controller.state.outcome)
    }

    @Test
    fun `witness from every generated level wins through the real controller`() {
        val generator = ArrowEscapeGenerator()
        for (seed in 0L..99L) {
            for (levelIndex in 0..2) {
                replayToWin(generator.generate(seed, levelIndex))
            }
        }
    }

    @Test
    fun `generation is deterministic per seed and levelIndex`() {
        val generator = ArrowEscapeGenerator()
        for ((seed, levelIndex) in listOf(0L to 0, 7L to 1, -42L to 3, 123456789L to 12)) {
            val first = generator.generate(seed, levelIndex)
            val second = generator.generate(seed, levelIndex)
            assertEquals(first, second)
        }
    }

    @Test
    fun `different seeds produce different boards`() {
        val generator = ArrowEscapeGenerator()
        val levels = (0L..19L).map { generator.generate(it, 0) }
        assertEquals(20, levels.map { it.initialState }.toSet().size)
    }

    @Test
    fun `generated boards respect config and the witness covers every arrow`() {
        val generator = ArrowEscapeGenerator()
        for (seed in 0L..99L) {
            for (levelIndex in 0..2) {
                val level = generator.generate(seed, levelIndex)
                val config = ArrowEscapeLevelConfig.forLevel(levelIndex)
                val state = level.initialState
                assertEquals(config.width, state.width)
                assertEquals(config.height, state.height)
                assertTrue(
                    "arrow count must be within 1..target: seed=$seed levelIndex=$levelIndex count=${state.arrows.size} target=${config.targetArrows}",
                    state.arrows.size in 1..config.targetArrows,
                )
                assertEquals(emptyList<String>(), state.removals)
                assertEquals(state.arrows.size, level.witness.size)
                val witnessIds = level.witness.map { (it as GameWitnessStep.Action<ArrowEscapeAction>).action.arrowId }
                assertEquals(witnessIds.size, witnessIds.distinct().size)
                assertEquals(state.arrows.map { it.id }.toSet(), witnessIds.toSet())
                assertEquals(Outcome.RUNNING, state.outcome)
            }
        }
    }

    @Test
    fun `witnesses for this fully discrete game contain no work steps`() {
        val generator = ArrowEscapeGenerator()
        for (seed in 0L..9L) {
            val level = generator.generate(seed, 0)
            assertTrue(level.witness.all { it is GameWitnessStep.Action<ArrowEscapeAction> })
        }
    }

    @Test
    fun `level config curve scales size and arrow target deterministically`() {
        assertEquals(5, ArrowEscapeLevelConfig.forLevel(0).width)
        assertEquals(4, ArrowEscapeLevelConfig.forLevel(0).targetArrows)
        assertEquals(6, ArrowEscapeLevelConfig.forLevel(1).width)
        assertEquals(5, ArrowEscapeLevelConfig.forLevel(1).targetArrows)
        assertEquals(7, ArrowEscapeLevelConfig.forLevel(2).width)
        assertEquals(6, ArrowEscapeLevelConfig.forLevel(2).targetArrows)
        assertEquals(5, ArrowEscapeLevelConfig.forLevel(3).width)
        assertEquals(7, ArrowEscapeLevelConfig.forLevel(3).targetArrows)
        val capped = ArrowEscapeLevelConfig.forLevel(30)
        assertEquals(5, capped.width)
        assertEquals(12, capped.targetArrows)
        try {
            ArrowEscapeLevelConfig.forLevel(-1)
            org.junit.Assert.fail("negative levelIndex must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
    }
}
