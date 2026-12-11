package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AntArtGameStepTest {

    @Test
    fun `jobs are visited in stable job-list order with row-major pixel selection`() {
        val spec = specOf(
            art("11", "11"),
            queue = emptyList(),
            jobs = listOf(job("a", 1, 1), job("b", 1, 1)),
        )
        val game = AntArtGame(spec)

        val result = game.step()

        assertEquals(
            listOf(
                CellRemoval(GridPosition(0, 0), ColorId(1), "a"),
                CellRemoval(GridPosition(0, 1), ColorId(1), "b"),
            ),
            result.removals,
        )
    }

    @Test
    fun `two jobs cannot consume the same pixel`() {
        val spec = specOf(art("1"), queue = emptyList(), jobs = listOf(job("a", 1, 1), job("b", 1, 1)))
        val game = AntArtGame(spec)

        val result = game.step()

        assertEquals(listOf(CellRemoval(GridPosition(0, 0), ColorId(1), "a")), result.removals)
        assertEquals(listOf(job("b", 1, 1)), result.state.activeJobs)
    }

    @Test
    fun `a later job in the same step sees removals made by earlier jobs`() {
        // (1,1) is only reachable once job "a" removes the (0,1) blocker this step.
        val spec = specOf(
            art(".2.", ".1.", "..."),
            queue = emptyList(),
            jobs = listOf(job("a", 2, 1), job("b", 1, 1)),
        )
        val game = AntArtGame(spec)

        val result = game.step()

        assertEquals(
            listOf(
                CellRemoval(GridPosition(0, 1), ColorId(2), "a"),
                CellRemoval(GridPosition(1, 1), ColorId(1), "b"),
            ),
            result.removals,
        )
    }

    @Test
    fun `exposure requires cardinal adjacency to empty or outside space, not diagonal`() {
        // Center pixel's only empty neighbor is diagonal (2,2); cardinals are all color 2.
        val spec = specOf(
            art("222", "212", "22."),
            queue = listOf(source("keep1", 2, 1), source("keep2", 2, 1)),
            jobs = listOf(job("blocked", 1, 1)),
            slots = 2,
        )
        val game = AntArtGame(spec)

        val result = game.step()

        assertTrue(result.removals.isEmpty())
        assertEquals(listOf(job("blocked", 1, 1)), result.state.activeJobs)
    }

    @Test
    fun `edge and corner pixels are exposed by the outside boundary`() {
        // 1x3 single color: only the ends are exposed first; the middle becomes exposed
        // after the left neighbor is removed.
        val spec = specOf(art("111"), queue = emptyList(), jobs = listOf(job("a", 1, 3)))
        val game = AntArtGame(spec)

        assertEquals(listOf(GridPosition(0, 0)), game.step().removals.map { it.position })
        assertEquals(listOf(GridPosition(0, 1)), game.step().removals.map { it.position })
        val third = game.step()
        assertEquals(listOf(GridPosition(0, 2)), third.removals.map { it.position })
        assertEquals(Outcome.WON, third.state.outcome)
    }

    @Test
    fun `first exposed match is the row-major earliest skipping blocked pixels`() {
        // (1,1),(1,2),(2,1),(2,2) are color 1 but fully enclosed; only (4,0) is exposed.
        val spec = specOf(
            art("22222", "21122", "21122", "22222", "1...."),
            queue = emptyList(),
            jobs = listOf(job("a", 1, 1)),
        )
        val game = AntArtGame(spec)

        val result = game.step()

        assertEquals(listOf(GridPosition(4, 0)), result.removals.map { it.position })
    }

    @Test
    fun `quota decrements once per step and job is removed when it reaches zero`() {
        val spec = specOf(art("11"), queue = emptyList(), jobs = listOf(job("a", 1, 2)))
        val game = AntArtGame(spec)

        val first = game.step()
        assertEquals(listOf(ActiveJob("a", ColorId(1), 1)), first.state.activeJobs)

        val second = game.step()
        assertEquals(emptyList<ActiveJob>(), second.state.activeJobs)
    }

    @Test
    fun `job does nothing in a step when no exposed matching pixel exists but keeps its quota`() {
        val spec = specOf(
            art("222", "212", "222"),
            queue = listOf(source("keep", 2, 1)),
            jobs = listOf(job("a", 1, 1)),
            slots = 2,
        )
        val game = AntArtGame(spec)

        val result = game.step()

        assertEquals(emptyList<CellRemoval>(), result.removals)
        assertEquals(listOf(job("a", 1, 1)), result.state.activeJobs)
    }

    @Test
    fun `no-op step with a legal dispatch remaining does not mutate state and is not a loss`() {
        // The blocked job cannot work, but s2 may still be dispatched, so the game stays RUNNING.
        val spec = specOf(
            art("222", "212", "222"),
            queue = listOf(source("s2", 2, 1)),
            jobs = listOf(job("a", 1, 1)),
            slots = 2,
        )
        val game = AntArtGame(spec)
        val before = game.state

        val result = game.step()

        assertEquals(emptyList<CellRemoval>(), result.removals)
        assertEquals(before.target, result.state.target)
        assertEquals(before.queuedSources, result.state.queuedSources)
        assertEquals(before.activeJobs, result.state.activeJobs)
        assertEquals(Outcome.RUNNING, result.state.outcome)
    }

    @Test
    fun `a step with no eligible work and no legal dispatch and no workable job loses`() {
        // Restored stuck state: blocked job, queue empty. A no-op step evaluates the full loss predicate.
        val stuck = GameState(
            target = art("222", "212", "222"),
            queuedSources = emptyList(),
            activeJobs = listOf(job("a", 1, 1)),
            maxActiveSlots = 2,
            outcome = Outcome.RUNNING,
        )
        val game = AntArtGame(specOf(art("222", "212", "222"), queue = emptyList()), stuck)

        val result = game.step()

        assertEquals(emptyList<CellRemoval>(), result.removals)
        assertEquals(Outcome.LOST, result.state.outcome)
    }

    @Test
    fun `step after terminal outcome returns the same state and no removals`() {
        val spec = specOf(art("1"), queue = listOf(source("s1", 1, 1)))
        val game = AntArtGame(spec)
        game.dispatch("s1")
        game.step() // wins
        val terminal = game.state
        assertEquals(Outcome.WON, terminal.outcome)

        val result = game.step()

        assertEquals(terminal, result.state)
        assertEquals(emptyList<CellRemoval>(), result.removals)
    }

    @Test
    fun `jobs of one color cannot remove pixels of another`() {
        val spec = specOf(art("21"), queue = emptyList(), jobs = listOf(job("a", 1, 1)))
        val game = AntArtGame(spec)

        val result = game.step()

        assertEquals(listOf(CellRemoval(GridPosition(0, 1), ColorId(1), "a")), result.removals)
        // The '2' pixel is untouched.
        assertEquals(ColorId(2), result.state.target.get(GridPosition(0, 0)))
    }

}
