package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AntArtGameOutcomeTest {

    @Test
    fun `win when target emptied and no sources or jobs remain`() {
        val spec = specOf(art("1"), queue = listOf(source("s1", 1, 1)))
        val game = AntArtGame(spec)

        game.dispatch("s1")
        val result = game.step()

        assertEquals(Outcome.WON, result.state.outcome)
    }

    @Test
    fun `win takes precedence over loss within the same step`() {
        // The final removal both empties the target and exhausts the last job. A loss
        // check that ran first would also match (no dispatch left, no job can work),
        // so asserting WON pins the precedence rule.
        val spec = specOf(
            art("12", "21"),
            queue = listOf(source("s1", 1, 2), source("s2", 2, 2)),
            slots = 2,
        )
        val game = AntArtGame(spec)
        game.dispatch("s1")
        game.dispatch("s2")

        game.step()
        val final = game.step()

        assertEquals(0, final.state.target.pixels.count { it != null })
        assertTrue(final.state.queuedSources.isEmpty())
        assertTrue(final.state.activeJobs.isEmpty())
        assertEquals(Outcome.WON, final.state.outcome)
    }

    @Test
    fun `full slot area with workable jobs is not a loss`() {
        val spec = specOf(
            art("11"),
            queue = listOf(source("s3", 1, 1)),
            jobs = listOf(job("a", 1, 1), job("b", 1, 1)),
            slots = 2,
        )
        val game = AntArtGame(spec)

        assertEquals(RejectionReason.SLOTS_FULL, game.dispatch("s3").rejectionReason)
        assertEquals(Outcome.RUNNING, game.state.outcome)

        game.step()

        // Both jobs completed, slots freed, queue releasable: still not terminal.
        assertEquals(Outcome.RUNNING, game.state.outcome)
        assertTrue(game.dispatch("s3").accepted)
    }

    @Test
    fun `full slot area with only blocked jobs and a pending queue is a loss`() {
        // No legal dispatch (slots full) and no job can do any work: pending quota does not save the game.
        val spec = specOf(
            art("222", "212", "222"),
            queue = listOf(source("pending", 2, 1)),
            jobs = listOf(job("blocked", 1, 2)),
            slots = 1,
        )
        val game = AntArtGame(spec)

        val result = game.step()

        assertEquals(emptyList<CellRemoval>(), result.removals)
        assertEquals(Outcome.LOST, result.state.outcome)
    }

    @Test
    fun `blocked job with an empty queue loses as soon as the dispatch that stuck it lands`() {
        // Only one queued source; after dispatching it, no legal dispatch remains and
        // the job cannot work, so the loss is evaluated at dispatch time.
        val spec = specOf(art("222", "212", "222"), queue = listOf(source("s1", 1, 1)), slots = 1)
        val game = AntArtGame(spec)

        val result = game.dispatch("s1")

        assertTrue(result.accepted)
        assertEquals(Outcome.LOST, result.state.outcome)
        assertEquals(RejectionReason.GAME_FINISHED, game.dispatch("s1").rejectionReason)
    }

    @Test
    fun `loss when queue is exhausted and the only job is blocked`() {
        val spec = specOf(art("222", "212", "222"), queue = emptyList(), jobs = listOf(job("a", 1, 3)))
        val game = AntArtGame(spec)

        val result = game.step()

        assertEquals(Outcome.LOST, result.state.outcome)
    }

    @Test
    fun `queued sources remain dispatchable while a blocked job occupies a free slot`() {
        // A blocked job does not force a loss while a legal dispatch exists.
        val spec = specOf(
            art("222", "212", "222"),
            queue = listOf(source("s2", 2, 1), source("s3", 2, 1)),
            jobs = listOf(job("a", 1, 1)),
            slots = 2,
        )
        val game = AntArtGame(spec)

        assertEquals(Outcome.RUNNING, game.step().state.outcome)
        assertTrue(game.dispatch("s2").accepted)
        assertEquals(Outcome.RUNNING, game.state.outcome)
    }
}
