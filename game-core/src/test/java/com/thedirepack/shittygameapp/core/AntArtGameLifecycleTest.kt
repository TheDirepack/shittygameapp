package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Source-queue and active-slot lifecycle: FIFO access, slot release, rejection
 * precedence when several conditions apply at once, and terminal transitions.
 */
class AntArtGameLifecycleTest {

    @Test
    fun `full slot area outranks an inaccessible source`() {
        // SLOTS_FULL, SOURCE_INACCESSIBLE (s2 is not the queue front) and nothing else
        // apply at once: precedence is GAME_FINISHED, then SLOTS_FULL, then
        // SOURCE_INACCESSIBLE.
        val spec = specOf(
            art("12"),
            queue = listOf(source("s1", 1, 1), source("s2", 2, 1)),
            jobs = listOf(job("busy", 1, 3)),
            slots = 1,
        )
        val game = AntArtGame(spec)
        val before = game.state

        val result = game.dispatch("s2")

        assertFalse(result.accepted)
        assertEquals(RejectionReason.SLOTS_FULL, result.rejectionReason)
        assertSame(before, result.state)
        assertSame(before, game.state)
    }

    @Test
    fun `terminal outcome outranks both full slots and an unknown id`() {
        // Full slots, a non-empty queue and an id that is neither the front nor the
        // second entry: only GAME_FINISHED may be reported.
        val spec = specOf(
            art("222", "212", "222"),
            queue = listOf(source("pending", 2, 1)),
            jobs = listOf(job("blocked", 1, 1)),
            slots = 1,
        )
        val game = AntArtGame(spec)
        assertEquals(Outcome.LOST, game.step().state.outcome)
        val terminal = game.state

        val result = game.dispatch("nowhere")

        assertFalse(result.accepted)
        assertEquals(RejectionReason.GAME_FINISHED, result.rejectionReason)
        assertSame(terminal, result.state)
        assertEquals(emptyList<CellRemoval>(), game.step().removals)
    }

    @Test
    fun `the queue is drained front-to-back across slot reuse cycles`() {
        val spec = specOf(
            art("112", "221"),
            queue = listOf(source("s1", 1, 1), source("s2", 2, 3), source("s3", 1, 2)),
            slots = 1,
        )
        val game = AntArtGame(spec)
        val order = mutableListOf<String>()
        while (game.state.outcome == Outcome.RUNNING) {
            val front = game.state.queuedSources.firstOrNull()
            if (front == null) {
                game.step()
                continue
            }
            val result = game.dispatch(front.id)
            if (result.accepted) {
                order += front.id
                game.step()
            } else {
                assertEquals(RejectionReason.SOURCE_INACCESSIBLE, result.rejectionReason)
                game.step()
            }
        }

        assertEquals(listOf("s1", "s2", "s3"), order)
        assertTrue(game.state.queuedSources.isEmpty())
        assertTrue(game.state.activeJobs.isEmpty())
        assertTrue(game.state.target.isEmpty())
        assertEquals(Outcome.WON, game.state.outcome)
    }

    @Test
    fun `a completed job frees its slot only after the step that exhausts it`() {
        val spec = specOf(
            art("111"),
            queue = listOf(source("s1", 1, 3), source("s2", 1, 1)),
            slots = 1,
        )
        val game = AntArtGame(spec)
        assertTrue(game.dispatch("s1").accepted)

        // Quota 3 with exactly three pixels: the job completes on the third step.
        assertEquals(2, game.step().state.activeJobs.first().remainingQuota)
        assertEquals(1, game.step().state.activeJobs.first().remainingQuota)
        val finished = game.step()
        assertTrue(finished.state.activeJobs.isEmpty())
        assertEquals(0, finished.state.target.pixels.count { it != null })
        assertEquals(Outcome.WON, finished.state.outcome)
        // A finished game keeps rejecting without mutating anything.
        val before = game.state
        assertEquals(RejectionReason.GAME_FINISHED, game.dispatch("s2").rejectionReason)
        assertSame(before, game.state)
    }

    @Test
    fun `leftover quota with no matching pixels left is a loss, not a win`() {
        // The target is empty but a job still holds quota, so the win predicate
        // (empty target, no queue, no jobs) is not met and the loss predicate is.
        val spec = specOf(
            art("1"),
            queue = emptyList(),
            jobs = listOf(job("a", 1, 1), job("b", 1, 4)),
            slots = 2,
        )
        val game = AntArtGame(spec)

        val result = game.step()

        assertEquals(listOf(CellRemoval(GridPosition(0, 0), ColorId(1), "a")), result.removals)
        assertTrue(result.state.target.isEmpty())
        assertEquals(listOf(job("b", 1, 4)), result.state.activeJobs)
        assertEquals(Outcome.LOST, result.state.outcome)
    }

    @Test
    fun `a skipped job still works on the next step when a later job exposed its pixels`() {
        // Job "a" is first in the list but its color is inaccessible at the start of the
        // step; job "b" removes the blocker, and "a" must then clear on the next step.
        val spec = specOf(
            art("21", "11"),
            queue = emptyList(),
            jobs = listOf(job("a", 1, 2), job("b", 2, 1)),
            slots = 2,
        )
        val game = AntArtGame(spec)

        val first = game.step()
        assertEquals(listOf(CellRemoval(GridPosition(0, 1), ColorId(2), "b")), first.removals)

        val second = game.step()
        assertEquals(
            listOf(
                CellRemoval(GridPosition(1, 0), ColorId(1), "a"),
            ),
            second.removals,
        )
        assertEquals(listOf(job("a", 1, 1)), second.state.activeJobs)
    }
}