package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Generator tests for sand_pits: determinism, layout bounds, chamber structure, receiver
 * placement, witness solvability through the real mode, and mid-witness restore.
 */
class SandPitsGeneratorTest {

    private val generator = SandPitsGenerator()

    /** Replays the level witness through the real mode, asserting every slide is accepted. */
    private fun replayToEnd(level: com.thedirepack.shittygameapp.core.GameLevel<SandPitsState, SandPitsAction>) {
        val controller = SandPitsMode().create(level, null)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    assertTrue(
                        "witness slide rejected (${result.rejectionCode}) for seed ${level.seed} " +
                            "level ${level.levelIndex}: ${step.action}",
                        result.accepted,
                    )
                }
                GameWitnessStep.Work -> controller.step()
            }
            assertTrue(
                "conservation broken during replay for seed ${level.seed}",
                controller.state.conservation().balanced,
            )
        }
        assertTrue(
            "witness must win for seed ${level.seed} level ${level.levelIndex} but was " +
                "${controller.state.outcome}",
            controller.state.outcome == Outcome.WON,
        )
    }

    @Test
    fun `exposes stable identity and version`() {
        assertEquals("sand_pits", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `negative level index is rejected`() {
        try {
            generator.generate(1L, -1)
            fail("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `generation is deterministic per seed and level index`() {
        for (seed in 1..60L) {
            for (levelIndex in 0..3) {
                val first = generator.generate(seed, levelIndex)
                val second = generator.generate(seed, levelIndex)
                val third = SandPitsGenerator().generate(seed, levelIndex)
                assertEquals("seed $seed level $levelIndex drifted", first, second)
                assertEquals("seed $seed level $levelIndex drifted across instances", first, third)
            }
        }
    }

    @Test
    fun `adversarial seeds are deterministic and well-formed`() {
        val seeds = listOf(
            0L,
            -1L,
            Long.MIN_VALUE,
            Long.MAX_VALUE,
            305419896L, // 0x12345678
            -6909725965990440504L, // splitmix-ish negative
            7L,
        )
        for (seed in seeds) {
            for (levelIndex in 0..2) {
                val first = generator.generate(seed, levelIndex)
                val second = generator.generate(seed, levelIndex)
                assertEquals("seed $seed level $levelIndex drifted", first, second)
                assertChamberLayout(first.initialState, seed, levelIndex)
            }
        }
    }

    @Test
    fun `level identity and contract hold`() {
        val level = generator.generate(42L, 2)
        assertEquals("sand_pits", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("sand_pits", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(42L, level.seed)
        assertEquals(2, level.levelIndex)
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
        assertTrue("a finite puzzle level carries a witness", level.witness.isNotEmpty())
        assertTrue(
            "the witness contains receiver work and settle work",
            level.witness.any { it is GameWitnessStep.Action } &&
                level.witness.any { it is GameWitnessStep.Work },
        )
    }

    @Test
    fun `chamber count grains and dimensions follow the documented ladder`() {
        for (levelIndex in 0..6) {
            val state = generator.generate(3L, levelIndex).initialState
            val expectedChambers = minOf(1 + levelIndex, 4)
            val expectedGrains = minOf(4 + levelIndex, 9)
            assertEquals("width for levelIndex $levelIndex", expectedChambers * 4 + 1, state.width)
            assertEquals("height for levelIndex $levelIndex", expectedGrains + 4, state.height)
            assertEquals("receiver count for levelIndex $levelIndex", expectedChambers, state.receivers.size)
            assertEquals(
                "total grain count for levelIndex $levelIndex",
                expectedChambers * expectedGrains,
                state.grainsInitial,
            )
            assertTrue("field grains for levelIndex $levelIndex", state.fieldGrains == state.grainsInitial)
            assertTrue(
                "every receiver starts empty for levelIndex $levelIndex",
                state.receivers.all { it.filled == 0 },
            )
        }
    }

    @Test
    fun `walls separate the chambers and no grain sits on a wall column`() {
        for (seed in 1..40L) {
            val state = generator.generate(seed, 3).initialState
            for (row in 0 until state.height) {
                for (wallColumn in 0 until state.width step 4) {
                    assertEquals(
                        "wall expected at row $row column $wallColumn for seed $seed",
                        SandPitsCell.Wall,
                        state.cellAt(row, wallColumn),
                    )
                }
            }
            for (position in state.grains()) {
                assertTrue(
                    "grain must never sit on a wall column for seed $seed: $position",
                    position.column % 4 != 0,
                )
            }
        }
    }

    @Test
    fun `receivers keep mouth capacity order and stay near their chamber solution`() {
        for (seed in 1..100L) {
            for (levelIndex in 0..3) {
                val state = generator.generate(seed, levelIndex).initialState
                assertEquals(
                    "receivers must stay ordered by column for seed $seed",
                    state.receivers.sortedBy { it.column },
                    state.receivers,
                )
                for (i in 0 until state.receivers.lastIndex) {
                    val left = state.receivers[i]
                    val right = state.receivers[i + 1]
                    assertTrue(
                        "receiver overlap for seed $seed level $levelIndex: ${left.id} ${right.id}",
                        left.mouthEnd <= right.mouthStart,
                    )
                }
                for (receiver in state.receivers) {
                    assertTrue(
                        "mouth inside the field for seed $seed level $levelIndex",
                        receiver.mouthEnd <= state.width && receiver.mouthStart >= 0,
                    )
                    assertEquals(
                        "every generated mouth is 3 wide for seed $seed",
                        3,
                        receiver.mouthWidth,
                    )
                }
                // Each chamber holds a single colour, mouths start within one column of the
                // chamber interior (the scramble is bounded by two columns).
                var chamber = 0
                while (chamber < state.receivers.size) {
                    val interior = chamber * 4 + 1
                    val offset = state.receivers[chamber].column - interior
                    assertTrue(
                        "receiver ${state.receivers[chamber].id} scrambled too far for seed $seed: " +
                            "offset $offset",
                        offset in -2..1,
                    )
                    chamber++
                }
            }
        }
    }

    @Test
    fun `per-chamber capacity equals per-chamber grain mass and colors are unique per chamber`() {
        for (seed in 1..80L) {
            for (levelIndex in 0..3) {
                val state = generator.generate(seed, levelIndex).initialState
                val grainsByColor = state.cells.filterIsInstance<SandPitsCell.Grain>()
                    .groupingBy { it.color }.eachCount()
                val capacityByColor = state.receivers.groupBy { it.color }
                    .mapValues { (_, receivers) -> receivers.sumOf { it.capacity } }
                assertEquals(
                    "capacity must equal grain mass per colour for seed $seed",
                    grainsByColor,
                    capacityByColor,
                )
                val colors = state.receivers.map { it.color }
                assertEquals(
                    "chambers must not share a colour for seed $seed level $levelIndex",
                    colors.size,
                    colors.distinct().size,
                )
                assertEquals(
                    "total capacity equals the initial grain count for seed $seed",
                    state.grainsInitial,
                    state.totalCapacity(),
                )
            }
        }
    }

    @Test
    fun `one hundred seeds produce witnesses that win through the real mode`() {
        for (seed in 1..100L) {
            val level = generator.generate(seed, (seed % 3).toInt())
            assertTrue("seed $seed: empty witness", level.witness.isNotEmpty())
            replayToEnd(level)
        }
    }

    @Test
    fun `witness work count stays bounded by the chamber size`() {
        for (seed in 1..60L) {
            val level = generator.generate(seed, 2)
            val settle = level.witness.count { it is GameWitnessStep.Work }
            // Height is at most 13 rows plus one exit row; a generous bound catches runaway loops.
            assertTrue(
                "seed $seed: settle steps $settle exceed the chamber height bound",
                settle <= level.initialState.height * 4,
            )
        }
    }

    @Test
    fun `restoring mid-witness resumes to the same final state`() {
        for (seed in listOf(1L, 17L, 64L, 99L)) {
            for (levelIndex in 0..2) {
                val level = generator.generate(seed, levelIndex)
                val full = SandPitsMode().create(level, null) as SandPitsController
                for (step in level.witness) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(full.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> full.step()
                    }
                }
                assertEquals(
                    "seed $seed level $levelIndex witness did not win",
                    Outcome.WON,
                    full.state.outcome,
                )

                val split = level.witness.size / 2
                val partial = SandPitsMode().create(level, null) as SandPitsController
                for (step in level.witness.take(split)) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(partial.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> partial.step()
                    }
                }
                val resumed = SandPitsMode().create(level, partial.state) as SandPitsController
                for (step in level.witness.drop(split)) {
                    when (step) {
                        is GameWitnessStep.Action -> assertTrue(resumed.dispatch(step.action).accepted)
                        GameWitnessStep.Work -> resumed.step()
                    }
                }
                assertEquals(
                    "seed $seed level $levelIndex: restored run diverged",
                    full.state,
                    resumed.state,
                )
                assertEquals(Outcome.WON, resumed.state.outcome)
            }
        }
    }

    /** Structural checks shared by the adversarial-seed test. */
    private fun assertChamberLayout(state: SandPitsState, seed: Long, levelIndex: Int) {
        assertTrue("positive dimensions for seed $seed", state.width > 0 && state.height > 0)
        assertEquals("row-major cells for seed $seed", state.width * state.height, state.cells.size)
        assertTrue("balanced conservation for seed $seed", state.conservation().balanced)
        assertEquals(
            "field grains match the counter for seed $seed",
            state.cells.count { it is SandPitsCell.Grain },
            state.fieldGrains,
        )
        assertEquals(
            "outcome must be RUNNING for a generated level, seed $seed",
            Outcome.RUNNING,
            state.outcome,
        )
        assertTrue(
            "generated level must be winnable-shaped for seed $seed level $levelIndex",
            state.totalCapacity() == state.grainsInitial,
        )
    }

    @Test
    fun `every generated grain can reach the bottom boundary under gravity`() {
        // Deterministic flood from every grain straight down its own column: no wall may block it.
        for (seed in 1..30L) {
            for (levelIndex in 0..3) {
                val state = generator.generate(seed, levelIndex).initialState
                for (grain in state.grains()) {
                    var row = grain.row
                    var reachable = true
                    while (row < state.height - 1 && reachable) {
                        row++
                        if (state.cellAt(row, grain.column) is SandPitsCell.Wall) reachable = false
                    }
                    assertTrue(
                        "grain at $grain cannot fall to the boundary for seed $seed level $levelIndex",
                        reachable,
                    )
                }
            }
        }
    }
}