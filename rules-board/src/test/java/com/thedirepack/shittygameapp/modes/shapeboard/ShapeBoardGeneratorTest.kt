package com.thedirepack.shittygameapp.modes.shapeboard

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeBoardGeneratorTest {

    private val generator = ShapeBoardGenerator()

    private fun dispatchWitness(
        level: GameLevel<ShapeBoardState, ShapeBoardAction>,
    ): com.thedirepack.shittygameapp.core.GameController<ShapeBoardState, ShapeBoardAction, ShapeBoardChange> {
        val controller = ShapeBoardMode().create(level)
        for (step in level.witness) {
            val action = (step as GameWitnessStep.Action<ShapeBoardAction>).action
            val result = controller.dispatch(action)
            assertTrue(
                "witness action $action must be accepted (seed=${level.seed}, index=${level.levelIndex}): ${result.rejectionCode}",
                result.accepted,
            )
        }
        return controller
    }

    @Test
    fun `generation is deterministic per seed and level index`() {
        for (seed in listOf(0L, 7L, 123456789L)) {
            for (levelIndex in listOf(0, 1, 5)) {
                val first = generator.generate(seed, levelIndex)
                val second = generator.generate(seed, levelIndex)
                assertEquals("seed=$seed index=$levelIndex", first, second)
            }
        }
    }

    @Test
    fun `different seeds and level indices produce different levels`() {
        val base = generator.generate(0L, 0)
        assertNotEquals(base, generator.generate(1L, 0))
        assertNotEquals(base, generator.generate(0L, 1))
        assertNotEquals(generator.generate(4L, 2), generator.generate(4L, 3))
    }

    @Test
    fun `generation is independent of call order`() {
        val fresh = generator.generate(77L, 1)
        for (seed in 0L until 32L) {
            generator.generate(seed, seed.toInt() % 4)
        }
        assertEquals(fresh, generator.generate(77L, 1))
    }

    @Test
    fun `even levels are endless and odd levels are finite one-line puzzles`() {
        for (seed in listOf(0L, 1L, 99L)) {
            for (levelIndex in 0..5) {
                val state = generator.generate(seed, levelIndex).initialState
                if (levelIndex % 2 == 0) {
                    assertEquals("seed=$seed index=$levelIndex", ShapeBoardTarget.Endless, state.target)
                    assertTrue("endless boards start empty", state.grid.occupied.isEmpty())
                } else {
                    assertEquals(ShapeBoardTarget.Lines(toWin = 1), state.target)
                    assertEquals("row 0 is complete except one gap", generator.size - 1, state.grid.occupied.count { it.row == 0 })
                    assertEquals("the keystone offer is the SINGLE", ShapeId.SINGLE, state.offers.first().shapeId)
                    assertEquals("two bag draws were consumed by the opening hand", 2, state.nextBagIndex)
                }
                assertEquals("levels use the configured square size", generator.size, state.grid.size)
            }
        }
    }

    @Test
    fun `hundred seeds - witnesses are legal and finite witnesses win through the real controller`() {
        for (seed in 0L until 100L) {
            for (levelIndex in 0..1) {
                val level = generator.generate(seed, levelIndex)
                assertTrue("witness must exist (seed=$seed index=$levelIndex)", level.witness.isNotEmpty())
                val controller = dispatchWitness(level)
                if (levelIndex % 2 == 1) {
                    assertEquals(
                        "finite witness must win (seed=$seed)",
                        Outcome.WON,
                        controller.state.outcome,
                    )
                } else {
                    assertEquals(
                        "endless witness must stay legal (seed=$seed)",
                        Outcome.RUNNING,
                        controller.state.outcome,
                    )
                }
            }
        }
    }

    @Test
    fun `hundred seeds - endless opening hands and refills follow the bag exactly`() {
        for (seed in 0L until 100L) {
            val level = generator.generate(seed, 0)
            val state = level.initialState
            val bagSeed = ShapeBag.bagSeedFor(seed, 0)

            assertEquals(
                (0 until ShapeBag.HAND_SIZE).map { ShapeBag.shapeAt(bagSeed, it) },
                state.offers.map { it.shapeId },
            )
            assertEquals(listOf("h0", "h1", "h2"), state.offers.map { it.id })
            assertEquals(ShapeBag.HAND_SIZE, state.nextBagIndex)

            // Deterministic action regression: consume the whole hand at first-fit anchors
            // and observe the deterministic refill.
            val controller = ShapeBoardMode().create(level)
            for (offer in state.offers.toList()) {
                val action = firstFitAction(controller.state, offer.id)
                assertTrue("offer ${offer.id} must fit (seed=$seed)", action != null)
                assertTrue(controller.dispatch(action!!).accepted)
            }
            val expectedRefill = ShapeBag.refill(bagSeed, firstIndex = ShapeBag.HAND_SIZE)
            assertEquals(expectedRefill.offers, controller.state.offers)
            assertEquals(2 * ShapeBag.HAND_SIZE, controller.state.nextBagIndex)
        }
    }

    @Test
    fun `finite witness places the keystone single exactly into the row-zero gap`() {
        for (seed in 0L until 20L) {
            val level = generator.generate(seed, 1)
            val state = level.initialState
            val gap = (0 until state.grid.size).first { GridPosition(0, it) !in state.grid.occupied }

            val last = (level.witness.last() as GameWitnessStep.Action<ShapeBoardAction>).action
                as ShapeBoardAction.Place
            assertEquals(ShapeBoardAction.Place("h0", 0, 0, gap), last)

            // Every other witness action parks a non-keystone offer without completing a line.
            for (step in level.witness.dropLast(1)) {
                val action = (step as GameWitnessStep.Action<ShapeBoardAction>).action
                    as ShapeBoardAction.Place
                assertTrue(action.row >= 1)
            }
        }
    }

    @Test
    fun `initial states are internally consistent`() {
        for (seed in 0L until 30L) {
            for (levelIndex in 0..1) {
                val state = generator.generate(seed, levelIndex).initialState
                assertEquals(Outcome.RUNNING, state.outcome)
                assertTrue(state.offers.isNotEmpty())
                assertEquals(state.offers.size, state.offers.map { it.id }.distinct().size)
                for (offer in state.offers) {
                    assertTrue(
                        "offer ${offer.shapeId} must fit the initial board (seed=$seed index=$levelIndex)",
                        ShapeBoardRules.fitsAnywhere(state.grid, offer.shapeId),
                    )
                }
                assertEquals(0L, state.score)
                assertEquals(0, state.linesCleared)
            }
        }
    }

    @Test
    fun `finite witnesses also win on other square board sizes`() {
        for (size in listOf(6, 11, 16)) {
            val sized = ShapeBoardGenerator(size)
            for (seed in 0L until 10L) {
                val level = sized.generate(seed, 1)
                val controller = dispatchWitness(level)
                assertEquals("size=$size seed=$seed", Outcome.WON, controller.state.outcome)
            }
            for (seed in 0L until 10L) {
                val level = sized.generate(seed, 0)
                val controller = dispatchWitness(level)
                assertEquals(Outcome.RUNNING, controller.state.outcome)
            }
        }
    }

    @Test
    fun `generator metadata follows the mode contract`() {
        assertEquals("shape_board", generator.id)
        assertEquals(1, generator.version)
        for (levelIndex in 0..3) {
            val level = generator.generate(0L, levelIndex)
            assertEquals("shape_board", level.gameId)
            assertEquals(1, level.rulesVersion)
            assertEquals("shape_board", level.generatorId)
            assertEquals(1, level.generatorVersion)
            assertEquals(0L, level.seed)
            assertEquals(levelIndex, level.levelIndex)
        }
    }

    @Test
    fun `generator rejects out-of-range sizes and negative indices`() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { ShapeBoardGenerator(5) }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { ShapeBoardGenerator(17) }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { generator.generate(1L, -1) }
    }
}
