package com.thedirepack.shittygameapp.core

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Differential model check against an independent transcription of the documented rules
 * (`docs/PROTOTYPE_API.md` controller behavior 1-9). No production rule file is reused:
 * exposure, dispatch precedence and atomicity, stable-order work, quota expiry and the
 * win/loss predicates are re-derived here, so a change to one side alone fails.
 *
 * Every state is additionally restored into a second engine before each action, which
 * keeps restore fidelity under check at every prefix of the run rather than only at the
 * end (restore must retain the supplied state verbatim and never re-derive its outcome).
 */
class AntArtGameRulesModelTest {

    @Test
    fun randomizedPlayMatchesTheReferenceModelAndRestoresContinuously() {
        var gamesFinished = 0
        var slotsFull = 0
        var sourceInaccessible = 0
        var accepted = 0
        var wins = 0
        var losses = 0
        var terminalTransitions = 0

        for (rngSeed in longArrayOf(424242L, 1L, -98765L, Long.MAX_VALUE)) {
            val rng = Random(rngSeed)
            for (trial in 0 until 1500) {
                var grid = randomArt(rng)
                var sources = randomSources(rng)
                // Degenerate specs are excluded on purpose: an empty art, or an
                // unreachable target with no sources, has no outcome that matches
                // re-evaluation, while LevelSpec forces outcome = RUNNING and the engine
                // takes a declared spec state verbatim. Those states never come out of a
                // generator (art is required to have pixels and sources cover its mass).
                while (grid.pixels.all { it == null } || sources.isEmpty()) {
                    grid = randomArt(rng)
                    sources = randomSources(rng)
                }
                val slots = 1 + rng.nextInt(4)
                val spec = specOf(grid, sources, emptyList(), slots)
                val game = AntArtGame(spec)
                val model = ModelState(grid.width, grid.height, grid.pixels, sources, emptyList(), slots)
                var previousOutcome = Outcome.RUNNING

                for (action in 0 until 24) {
                    val before = game.state
                    val restored = AntArtGame(spec, before)
                    assertEquals("restore must be verbatim (trial $trial action $action)", before, restored.state)

                    if (rng.nextInt(3) == 0) {
                        val id = if (rng.nextInt(4) == 0) "bogus-${rng.nextInt(5)}" else pickId(rng, model)
                        val result = game.dispatch(id)
                        val restoredResult = restored.dispatch(id)
                        val modelResult = model.dispatch(id)
                        assertEquals("restored dispatch agrees (trial $trial action $action)", modelResult.first, restoredResult.accepted)
                        assertEquals("restored reason agrees (trial $trial action $action)", modelResult.second, restoredResult.rejectionReason)
                        assertEquals("restored state agrees (trial $trial action $action)", restoredResult.state, restored.state)
                        assertEquals("dispatch acceptance for $id (trial $trial action $action)", modelResult.first, result.accepted)
                        assertEquals("rejection reason for $id (trial $trial action $action)", modelResult.second, result.rejectionReason)
                        when (result.rejectionReason) {
                            null -> accepted++
                            RejectionReason.GAME_FINISHED -> gamesFinished++
                            RejectionReason.SOURCE_INACCESSIBLE -> sourceInaccessible++
                            RejectionReason.SLOTS_FULL -> slotsFull++
                        }
                    } else {
                        val result = game.step()
                        val restoredStep = restored.step()
                        val modelStep = model.step()
                        assertEquals("restored step removals agree (trial $trial action $action)", modelStep, restoredStep.removals)
                        assertEquals("restored step state agrees (trial $trial action $action)", restoredStep.state, restored.state)
                        assertEquals("removals (trial $trial action $action)", modelStep, result.removals)
                    }
                    assertEquals("state (trial $trial action $action)", model.snapshot(), game.state)

                    val outcome = game.state.outcome
                    if (outcome != previousOutcome) {
                        terminalTransitions++
                        when (outcome) {
                            Outcome.WON -> wins++
                            Outcome.LOST -> losses++
                            Outcome.RUNNING -> {}
                        }
                    }
                    previousOutcome = outcome
                }
            }
        }

        // Coverage guard: the sweep must actually reach every rejection reason and both
        // terminal outcomes, otherwise the comparison above would prove very little.
        assertTrue("GAME_FINISHED rejections were never observed", gamesFinished > 0)
        assertTrue("SLOTS_FULL rejections were never observed", slotsFull > 0)
        assertTrue("SOURCE_INACCESSIBLE rejections were never observed", sourceInaccessible > 0)
        assertTrue("accepted dispatches were never observed", accepted > 0)
        assertTrue("wins were never observed", wins > 0)
        assertTrue("losses were never observed", losses > 0)
        assertTrue("terminal transitions were never observed", terminalTransitions > 0)
    }

    private fun assertTrue(message: String, value: Boolean) {
        if (!value) throw AssertionError(message)
    }

    private fun pickId(rng: Random, model: ModelState): String {
        if (model.queued.isEmpty() || rng.nextInt(6) == 0) return "bogus"
        return model.queued[rng.nextInt(model.queued.size)].id
    }

    private fun randomArt(rng: Random): PixelGrid {
        val colors = 1 + rng.nextInt(3)
        val width = 1 + rng.nextInt(5)
        val height = 1 + rng.nextInt(5)
        val pixels = ArrayList<ColorId?>(width * height)
        for (i in 0 until width * height) pixels += if (rng.nextInt(6) == 0) null else ColorId(1 + rng.nextInt(colors))
        return PixelGrid(width, height, pixels)
    }

    private fun randomSources(rng: Random): List<SourceContainer> {
        val colors = 1 + rng.nextInt(3)
        return (0 until 1 + rng.nextInt(5)).map { SourceContainer("s$it", ColorId(1 + rng.nextInt(colors)), 1 + rng.nextInt(4)) }
    }

    /** Independent transcription of the documented controller rules. */
    private class ModelState(
        private val width: Int,
        private val height: Int,
        grid: List<ColorId?>,
        val queued: List<SourceContainer>,
        val jobs: List<ActiveJob>,
        private val slots: Int,
    ) {
        private var grid: MutableList<ColorId?> = grid.toMutableList()
        private var queuedNow: List<SourceContainer> = queued
        private var jobsNow: List<ActiveJob> = jobs

        fun snapshot(): GameState =
            GameState(
                target = PixelGrid(width, height, grid.toList()),
                queuedSources = queuedNow,
                activeJobs = jobsNow,
                maxActiveSlots = slots,
                outcome = evaluate(),
            )

        private fun isExposed(row: Int, column: Int): Boolean {
            if (row !in 0 until height || column !in 0 until width) return true
            return grid[row * width + column] == null
        }

        private fun exposedNeighbor(row: Int, column: Int): Boolean =
            isExposed(row - 1, column) || isExposed(row + 1, column) || isExposed(row, column - 1) || isExposed(row, column + 1)

        private fun firstExposed(color: ColorId): GridPosition? {
            for (row in 0 until height) {
                for (column in 0 until width) {
                    if (grid[row * width + column] != color) continue
                    if (exposedNeighbor(row, column)) return GridPosition(row, column)
                }
            }
            return null
        }

        fun dispatch(id: String): Pair<Boolean, RejectionReason?> {
            if (evaluate() != Outcome.RUNNING) return false to RejectionReason.GAME_FINISHED
            if (jobsNow.size >= slots) return false to RejectionReason.SLOTS_FULL
            val first = queuedNow.firstOrNull()
            if (first == null || first.id != id) return false to RejectionReason.SOURCE_INACCESSIBLE
            queuedNow = queuedNow.drop(1)
            jobsNow = jobsNow + ActiveJob(first.id, first.color, first.quota)
            return true to null
        }

        fun step(): List<CellRemoval> {
            if (evaluate() != Outcome.RUNNING) return emptyList()
            val removals = mutableListOf<CellRemoval>()
            val surviving = mutableListOf<ActiveJob>()
            for (job in jobsNow) {
                val position = firstExposed(job.color)
                if (position == null) {
                    surviving += job
                    continue
                }
                grid[position.row * width + position.column] = null
                removals += CellRemoval(position, job.color, job.sourceId)
                val remaining = job.remainingQuota - 1
                if (remaining > 0) surviving += job.copy(remainingQuota = remaining)
            }
            jobsNow = surviving
            return removals
        }

        private fun evaluate(): Outcome {
            if (grid.all { it == null } && queuedNow.isEmpty() && jobsNow.isEmpty()) return Outcome.WON
            if (queuedNow.isNotEmpty() && jobsNow.size < slots) return Outcome.RUNNING
            if (jobsNow.any { firstExposed(it.color) != null }) return Outcome.RUNNING
            return Outcome.LOST
        }
    }
}