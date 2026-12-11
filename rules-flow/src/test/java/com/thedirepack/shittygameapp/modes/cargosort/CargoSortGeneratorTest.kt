package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import java.lang.Math.floorMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CargoSortGeneratorTest {

    private val generator = CargoSortGenerator()

    @Test
    fun `exposes stable identity`() {
        assertEquals("cargo_sort", generator.id)
        assertEquals(1, generator.version)
    }

    @Test
    fun `is deterministic per seed and level index`() {
        for (seed in 1L..20L) {
            assertEquals(generator.generate(seed, 0), generator.generate(seed, 0))
            assertEquals(generator.generate(seed, 3), generator.generate(seed, 3))
        }
    }

    @Test
    fun `different level indices produce different levels`() {
        assertNotEquals(generator.generate(5L, 0), generator.generate(5L, 1))
        assertNotEquals(generator.generate(5L, 1), generator.generate(5L, 2))
    }

    @Test
    fun `level identity and contract hold`() {
        val level = generator.generate(42L, 2)
        assertEquals("cargo_sort", level.gameId)
        assertEquals(1, level.rulesVersion)
        assertEquals("cargo_sort", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertEquals(42L, level.seed)
        assertEquals(2, level.levelIndex)
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
        assertTrue(level.witness.isNotEmpty())
    }

    @Test
    fun `one hundred twenty seeds produce witnesses that win through the real controller`() {
        for (seed in 1L..120L) {
            val level = generator.generate(seed, (seed % 3).toInt())
            assertTrue("seed $seed: empty witness", level.witness.isNotEmpty())
            assertEquals(
                "seed $seed level ${seed % 3}: witness did not win",
                Outcome.WON,
                CargoSortTestSupport.replay(level),
            )
        }
    }

    @Test
    fun `generated layouts respect the documented bounds`() {
        for (seed in 1L..120L) {
            val state = generator.generate(seed, 0).initialState
            assertTrue("seed $seed: loopSize ${state.loopSize}", state.loopSize in 8..12)
            assertTrue("seed $seed: maxBatchSize ${state.maxBatchSize}", state.maxBatchSize in 2..3)
            assertTrue("seed $seed: source count ${state.sources.size}", state.sources.size in 2..3)
            assertTrue("seed $seed: receiver count ${state.receivers.size}", state.receivers.size in 2..3)
            assertTrue("seed $seed: loop must start empty", state.slots.all { it == 0 })
            assertTrue("seed $seed: sources must be loaded", state.sources.all { it.queue.isNotEmpty() })
            state.sources.forEach { source ->
                assertTrue("seed $seed: queue length bound", source.queue.size <= CargoSortState.MAX_QUEUE_LENGTH)
                assertTrue("seed $seed: queue colors must be positive", source.queue.all { it >= 1 })
            }
            state.receivers.forEach { receiver ->
                assertTrue("seed $seed: receiver demand bound", receiver.demand in 1..6)
                assertEquals("seed $seed: nothing delivered at start", 0, receiver.delivered)
            }
        }
    }

    @Test
    fun `generated slot assignment keeps entrances and receivers apart`() {
        for (seed in 1L..120L) {
            val state = generator.generate(seed, 0).initialState
            val entrances = state.sources.map { it.entranceSlot }
            val receiverSlots = state.receivers.map { it.slot }
            assertEquals("seed $seed: distinct entrances", entrances.size, entrances.toSet().size)
            assertEquals("seed $seed: distinct receiver slots", receiverSlots.size, receiverSlots.toSet().size)
            assertTrue(
                "seed $seed: entrances and receivers overlap",
                entrances.toSet().intersect(receiverSlots.toSet()).isEmpty(),
            )
            for (source in state.sources) {
                for (receiver in state.receivers) {
                    val behind = floorMod(source.entranceSlot - receiver.slot, state.loopSize)
                    assertTrue(
                        "seed $seed: receiver ${receiver.slot} sits in the loading zone of " +
                            "entrance ${source.entranceSlot} (offset $behind, batch ${state.maxBatchSize})",
                        behind >= state.maxBatchSize,
                    )
                }
            }
        }
    }

    @Test
    fun `generated demand exactly matches the queued supply per color`() {
        for (seed in 1L..120L) {
            val state = generator.generate(seed, (seed % 4).toInt()).initialState
            val queued = state.sources.flatMap { it.queue }.groupingBy { it }.eachCount()
            val demand = state.receivers.groupBy { it.color }.mapValues { (_, receivers) ->
                receivers.sumOf { it.demand }
            }
            assertEquals("seed $seed: demand must equal supply per color", queued, demand)
            CargoSortTestSupport.assertConservation(state, "seed $seed initial state")
            assertTrue("seed $seed: at least two colors", queued.keys.size in 2..3)
        }
    }

    @Test
    fun `witness actions only release known sources and interleave with work`() {
        for (seed in 1L..120L) {
            val level = generator.generate(seed, 0)
            val sourceIds = level.initialState.sources.map { it.id }.toSet()
            var actions = 0
            var work = 0
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> {
                        actions++
                        val action = step.action as? CargoSortAction.Release
                        assertTrue("seed $seed: unexpected witness action $step", action != null)
                        assertTrue(
                            "seed $seed: witness releases unknown source ${action!!.sourceId}",
                            action.sourceId in sourceIds,
                        )
                    }
                    GameWitnessStep.Work -> work++
                }
            }
            assertTrue("seed $seed: witness must release cargo", actions >= 2)
            assertTrue("seed $seed: witness must advance the loop", work >= 1)
        }
    }

    @Test
    fun `restoring mid-witness resumes to the same final state`() {
        for (seed in intArrayOf(1, 17, 64, 99).map { it.toLong() }) {
            val level = generator.generate(seed, 1)
            val full = CargoSortMode().create(level, null)
            for (step in level.witness) {
                when (step) {
                    is GameWitnessStep.Action -> check(full.dispatch(step.action).accepted)
                    GameWitnessStep.Work -> full.step()
                }
            }
            assertEquals(Outcome.WON, full.state.outcome)

            // Replay only the first half through one controller, then restore into a fresh one.
            val split = level.witness.size / 2
            val partial = CargoSortMode().create(level, null)
            for (step in level.witness.take(split)) {
                when (step) {
                    is GameWitnessStep.Action -> check(partial.dispatch(step.action).accepted)
                    GameWitnessStep.Work -> partial.step()
                }
            }
            val resumed = CargoSortMode().create(level, partial.state)
            for (step in level.witness.drop(split)) {
                when (step) {
                    is GameWitnessStep.Action -> check(resumed.dispatch(step.action).accepted)
                    GameWitnessStep.Work -> resumed.step()
                }
            }
            assertEquals("seed $seed: restored run diverged", full.state, resumed.state)
            assertEquals(Outcome.WON, resumed.state.outcome)
        }
    }

    @Test
    fun `witness lengths stay bounded`() {
        for (seed in 1L..120L) {
            val level = generator.generate(seed, 0)
            // Total supply is at most 18 boxes; a generous bound keeps witnesses compact.
            val supply = level.initialState.sources.sumOf { it.queue.size }
            assertTrue(
                "seed $seed: witness ${level.witness.size} too long for supply $supply",
                level.witness.size <= supply * (level.initialState.loopSize + 4) + 16,
            )
        }
    }
}
