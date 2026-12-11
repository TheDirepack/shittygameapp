package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AntArtGameDispatchTest {

    @Test
    fun `accepted dispatch moves first queued source into an active job atomically`() {
        val spec = specOf(art("12"), queue = listOf(source("s1", 1, 1), source("s2", 2, 2)))
        val game = AntArtGame(spec)

        val result = game.dispatch("s1")

        assertTrue(result.accepted)
        assertEquals(null, result.rejectionReason)
        val state = result.state
        assertEquals(listOf(source("s2", 2, 2)), state.queuedSources)
        assertEquals(listOf(ActiveJob("s1", ColorId(1), 1)), state.activeJobs)
        // The source exists in exactly one place.
        assertTrue(state.queuedSources.none { it.id == "s1" })
        assertSame(state, game.state)
    }

    @Test
    fun `dispatch rejects second queued source with SOURCE_INACCESSIBLE and leaves state unchanged`() {
        val spec = specOf(art("12"), queue = listOf(source("s1", 1, 1), source("s2", 2, 1)))
        val game = AntArtGame(spec)
        val before = game.state

        val result = game.dispatch("s2")

        assertEquals(false, result.accepted)
        assertEquals(RejectionReason.SOURCE_INACCESSIBLE, result.rejectionReason)
        assertSame(before, result.state)
        assertSame(before, game.state)
    }

    @Test
    fun `dispatch rejects unknown source id`() {
        val spec = specOf(art("12"), queue = listOf(source("s1", 1, 1)))
        val game = AntArtGame(spec)

        val result = game.dispatch("nope")

        assertEquals(RejectionReason.SOURCE_INACCESSIBLE, result.rejectionReason)
        assertSame(game.state, result.state)
    }

    @Test
    fun `dispatch rejects when queue is empty`() {
        val spec = specOf(art("12"), queue = emptyList(), jobs = listOf(job("s0", 1, 1)))
        val game = AntArtGame(spec)

        val result = game.dispatch("s0")

        assertEquals(RejectionReason.SOURCE_INACCESSIBLE, result.rejectionReason)
        assertSame(game.state, result.state)
    }

    @Test
    fun `dispatch rejects when all slots are occupied and leaves state unchanged`() {
        val spec = specOf(art("12"), queue = listOf(source("s2", 2, 1)), jobs = listOf(job("s1", 1, 3)), slots = 1)
        val game = AntArtGame(spec)
        val before = game.state

        val result = game.dispatch("s2")

        assertEquals(RejectionReason.SLOTS_FULL, result.rejectionReason)
        assertSame(before, result.state)
        assertSame(before, game.state)
    }

    @Test
    fun `rejected dispatch after terminal outcome reports GAME_FINISHED even with full slots`() {
        // Reach LOST: full slot area, blocked jobs, pending work in the queue.
        val spec = specOf(
            art("222", "212", "222"),
            queue = listOf(source("pending", 2, 1)),
            jobs = listOf(job("blocked", 1, 1)),
            slots = 1,
        )
        val game = AntArtGame(spec)
        game.step() // no work possible; no legal dispatch (slots full) -> LOST
        assertEquals(Outcome.LOST, game.state.outcome)
        val before = game.state

        val result = game.dispatch("pending")

        assertEquals(RejectionReason.GAME_FINISHED, result.rejectionReason)
        assertSame(before, result.state)
    }

    @Test
    fun `completed job frees its slot for the next dispatch`() {
        val spec = specOf(art("12"), queue = listOf(source("s1", 1, 1), source("s2", 2, 1)), slots = 1)
        val game = AntArtGame(spec)

        assertTrue(game.dispatch("s1").accepted)
        assertEquals(RejectionReason.SLOTS_FULL, game.dispatch("s2").rejectionReason)

        game.step() // s1 quota consumed, job completes and is removed

        val second = game.dispatch("s2")
        assertTrue(second.accepted)
        assertEquals(listOf(ActiveJob("s2", ColorId(2), 1)), game.state.activeJobs)
    }

    @Test
    fun `accepted dispatch produces a new state instance`() {
        val spec = specOf(art("12"), queue = listOf(source("s1", 1, 1)))
        val game = AntArtGame(spec)
        val before = game.state

        val result = game.dispatch("s1")

        assertNotSame(before, result.state)
    }
}
