package com.thedirepack.shittygameapp.verification

import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.RejectionReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AntArtGameMechanicsTest {

    private fun game(spec: com.thedirepack.shittygameapp.core.LevelSpec) = AntArtGame(spec)

    @Test
    fun `dispatch moves first queued source into an active job exactly once`() {
        val spec = handSpec(
            2, 2, gridOf(2, 2, "12", "21"),
            listOf(source("a", 1, 1), source("b", 2, 1)),
        )
        val g = game(spec)
        val result = g.dispatch("a")
        assertTrue(result.accepted)
        assertNull(result.rejectionReason)
        val state = result.state
        assertEquals(listOf("b"), state.queuedSources.map { it.id })
        assertEquals(listOf("a"), state.activeJobs.map { it.sourceId })
        // A source exists in exactly one place.
        assertTrue(state.queuedSources.none { q -> state.activeJobs.any { it.sourceId == q.id } })
    }

    @Test
    fun `dispatch rejects second queued source with SOURCE_INACCESSIBLE and leaves state unchanged`() {
        val spec = handSpec(
            2, 2, gridOf(2, 2, "11", "22"),
            listOf(source("a", 1, 1), source("b", 2, 1)),
        )
        val g = game(spec)
        val before = g.state
        val result = g.dispatch("b")
        assertEquals(false, result.accepted)
        assertEquals(RejectionReason.SOURCE_INACCESSIBLE, result.rejectionReason)
        assertEquals(before, result.state)
        assertEquals(before, g.state)
    }

    @Test
    fun `dispatch rejects unknown source id`() {
        val spec = handSpec(2, 1, gridOf(2, 1, "11"), listOf(source("a", 1, 1)))
        val g = game(spec)
        val before = g.state
        val result = g.dispatch("nope")
        assertEquals(RejectionReason.SOURCE_INACCESSIBLE, result.rejectionReason)
        assertEquals(before, g.state)
    }

    @Test
    fun `dispatch with an empty queue is SOURCE_INACCESSIBLE`() {
        // Art is blue; the single blue job is dispatched (game still RUNNING because the
        // job can work). The queue is now empty, so any further dispatch is rejected.
        val spec = handSpec(
            2, 1, gridOf(2, 1, "22"),
            listOf(source("b", 2, 1)),
        )
        val g = game(spec)
        assertTrue(g.dispatch("b").accepted)
        val before = g.state
        val result = g.dispatch("b")
        assertEquals(RejectionReason.SOURCE_INACCESSIBLE, result.rejectionReason)
        assertEquals(before, g.state)
    }

    @Test
    fun `dispatch into a full slot area is SLOTS_FULL and atomic`() {
        val spec = handSpec(
            3, 1, gridOf(3, 1, "111"),
            listOf(source("a", 1, 1), source("b", 1, 1), source("c", 1, 1)),
            maxActiveSlots = 2,
        )
        val g = game(spec)
        assertTrue(g.dispatch("a").accepted)
        assertTrue(g.dispatch("b").accepted)
        val before = g.state
        val result = g.dispatch("c")
        assertEquals(RejectionReason.SLOTS_FULL, result.rejectionReason)
        assertEquals(before, result.state)
        assertEquals(before, g.state)
    }

    @Test
    fun `full slot area with workable jobs is not a loss`() {
        val spec = handSpec(
            3, 1, gridOf(3, 1, "111"),
            listOf(source("a", 1, 1), source("b", 1, 1), source("c", 1, 1)),
            maxActiveSlots = 2,
        )
        val g = game(spec)
        g.dispatch("a")
        g.dispatch("b")
        assertEquals(Outcome.RUNNING, g.state.outcome)
    }

    @Test
    fun `dispatch after terminal outcome is GAME_FINISHED and atomic`() {
        val spec = handSpec(1, 1, gridOf(1, 1, "1"), listOf(source("a", 1, 1)))
        val g = game(spec)
        g.dispatch("a")
        g.step()
        assertEquals(Outcome.WON, g.state.outcome)
        val before = g.state
        val result = g.dispatch("a")
        assertEquals(RejectionReason.GAME_FINISHED, result.rejectionReason)
        assertEquals(before, result.state)
        assertEquals(before, g.state)
    }

    @Test
    fun `step after terminal outcome is a no-op`() {
        val spec = handSpec(1, 1, gridOf(1, 1, "1"), listOf(source("a", 1, 1)))
        val g = game(spec)
        g.dispatch("a")
        g.step()
        val before = g.state
        val result = g.step()
        assertTrue(result.removals.isEmpty())
        assertEquals(before, result.state)
    }

    @Test
    fun `step with no active jobs removes nothing and does not mutate`() {
        val spec = handSpec(2, 2, gridOf(2, 2, "12", "21"), listOf(source("a", 1, 1)))
        val g = game(spec)
        val before = g.state
        val result = g.step()
        assertTrue(result.removals.isEmpty())
        assertEquals(before, result.state)
    }

    @Test
    fun `step removes the first exposed pixel in row-major order`() {
        // All of row 0 exposed (top edge). Row-major => (0,0) first.
        val spec = handSpec(3, 2, gridOf(3, 2, "111", "111"), listOf(source("a", 1, 3)))
        val g = game(spec)
        g.dispatch("a")
        val r1 = g.step()
        assertEquals(1, r1.removals.size)
        assertEquals(0, r1.removals[0].position.row)
        assertEquals(0, r1.removals[0].position.column)
        val r2 = g.step()
        assertEquals(0, r2.removals[0].position.row)
        assertEquals(1, r2.removals[0].position.column)
    }

    @Test
    fun `interior pixel is only removed after a neighbor is removed`() {
        // 3x3 solid red block. The center has no empty neighbor, so it cannot be
        // exposed until at least one of its four neighbors has been removed.
        val spec = handSpec(3, 3, gridOf(3, 3, "111", "111", "111"), listOf(source("a", 1, 9)))
        val g = game(spec)
        g.dispatch("a")
        val removed = mutableListOf<Pair<Int, Int>>()
        repeat(9) {
            val result = g.step()
            assertEquals(1, result.removals.size)
            val pos = result.removals[0].position
            if (pos.row == 1 && pos.column == 1) {
                val neighbors = listOf(0 to 1, 2 to 1, 1 to 0, 1 to 2)
                assertTrue(
                    "center removed before any neighbor; removals so far: $removed",
                    neighbors.any { it in removed },
                )
            }
            removed += pos.row to pos.column
        }
        assertEquals(9, removed.toSet().size)
        assertEquals(Outcome.WON, g.state.outcome)
    }

    @Test
    fun `job quota decrements by one per removal and job is removed at zero`() {
        val spec = handSpec(2, 1, gridOf(2, 1, "11"), listOf(source("a", 1, 2)))
        val g = game(spec)
        g.dispatch("a")
        g.step()
        assertEquals(1, g.state.activeJobs.single().remainingQuota)
        g.step()
        assertTrue(g.state.activeJobs.isEmpty())
    }

    @Test
    fun `two active jobs cannot consume the same pixel`() {
        // One exposed red pixel; two red jobs. First job takes it; second gets nothing.
        val spec = handSpec(1, 1, gridOf(1, 1, "1"), listOf(source("a", 1, 1), source("b", 1, 1)))
        val g = game(spec)
        g.dispatch("a")
        g.dispatch("b")
        val result = g.step()
        assertEquals(1, result.removals.size)
        assertEquals("a", result.removals[0].sourceId)
    }

    @Test
    fun `exposure is recomputed after every removal within a step`() {
        // Single column of red. Only (0,0) is exposed initially. After job a removes (0,0),
        // (1,0) becomes exposed in the same step and job b may take it — order is job order.
        val spec = handSpec(1, 2, gridOf(1, 2, "1", "1"), listOf(source("a", 1, 1), source("b", 1, 1)))
        val g = game(spec)
        g.dispatch("a")
        g.dispatch("b")
        val result = g.step()
        assertEquals(listOf(0, 1), result.removals.map { it.position.row })
        assertEquals(listOf("a", "b"), result.removals.map { it.sourceId })
    }

    @Test
    fun `jobs are visited in stable job-list order within a step`() {
        val spec = handSpec(
            2, 2, gridOf(2, 2, "12", "21"),
            listOf(source("blue-first", 2, 1), source("red-first", 1, 1)),
        )
        val g = game(spec)
        g.dispatch("blue-first")
        g.dispatch("red-first")
        val result = g.step()
        // Jobs visited in job-list order: blue-first (removes a blue), then red-first.
        assertEquals(listOf("blue-first", "red-first"), result.removals.map { it.sourceId })
    }

    @Test
    fun `loss when no dispatch is possible and no job can work`() {
        // Art is solid blue; the only source is red. Dispatch it, then the job can never work.
        val spec = handSpec(3, 3, gridOf(3, 3, "222", "222", "222"), listOf(source("a", 1, 1)))
        val g = game(spec)
        g.dispatch("a")
        assertEquals(Outcome.LOST, g.state.outcome)
    }

    @Test
    fun `no-op step alone does not produce a loss while a legal dispatch remains`() {
        // Art is solid blue; both jobs are red and can never work. One slot stays free
        // and the queue is non-empty, so a legal dispatch exists -> RUNNING, not LOST.
        val spec = handSpec(
            3, 3, gridOf(3, 3, "222", "222", "222"),
            listOf(source("stuck", 1, 1), source("also-stuck", 1, 1)),
            maxActiveSlots = 2,
        )
        val g = game(spec)
        g.dispatch("stuck") // cannot work (art is all blue), but slots are not full
        assertEquals(Outcome.RUNNING, g.state.outcome)
        val before = g.state
        val result = g.step() // no-op: the stuck job has no matching pixel
        assertTrue(result.removals.isEmpty())
        assertEquals(Outcome.RUNNING, result.state.outcome)
        assertEquals(before, result.state)
    }

    @Test
    fun `win requires emptying the target and draining queue and jobs`() {
        val spec = handSpec(1, 1, gridOf(1, 1, "1"), listOf(source("a", 1, 1)))
        val g = game(spec)
        g.dispatch("a")
        assertEquals(Outcome.RUNNING, g.state.outcome)
        g.step()
        assertEquals(Outcome.WON, g.state.outcome)
        assertTrue(g.state.target.isEmpty())
        assertTrue(g.state.queuedSources.isEmpty())
        assertTrue(g.state.activeJobs.isEmpty())
    }

    @Test
    fun `win takes precedence - final clearing step reports WON not LOST`() {
        // Last pixel removed in this step also empties the queue and jobs.
        val spec = handSpec(1, 2, gridOf(1, 2, "1", "1"), listOf(source("a", 1, 2)))
        val g = game(spec)
        g.dispatch("a")
        g.step()
        val result = g.step()
        assertEquals(Outcome.WON, result.state.outcome)
    }

    @Test
    fun `dispatch is rejected with GAME_FINISHED after a loss too`() {
        val spec = handSpec(1, 1, gridOf(1, 1, "2"), listOf(source("a", 1, 1)))
        val g = game(spec)
        g.dispatch("a") // can never work -> LOST
        assertEquals(Outcome.LOST, g.state.outcome)
        val result = g.dispatch("a")
        assertEquals(RejectionReason.GAME_FINISHED, result.rejectionReason)
    }

    @Test
    fun `dispatching all queued sources in order works across slot lifecycle`() {
        val spec = handSpec(
            2, 1, gridOf(2, 1, "11"),
            listOf(source("a", 1, 1), source("b", 1, 1)),
            maxActiveSlots = 1,
        )
        val g = game(spec)
        assertTrue(g.dispatch("a").accepted)
        // Slot full: b must wait.
        assertEquals(RejectionReason.SLOTS_FULL, g.dispatch("b").rejectionReason)
        g.step() // a finishes (quota 1), slot frees
        assertTrue(g.state.activeJobs.isEmpty())
        assertTrue(g.dispatch("b").accepted)
        g.step()
        assertEquals(Outcome.WON, g.state.outcome)
    }

    @Test
    fun `restored terminal state stays terminal and rejects dispatch`() {
        val spec = handSpec(1, 1, gridOf(1, 1, "1"), listOf(source("a", 1, 1)))
        val g = game(spec)
        g.dispatch("a")
        g.step()
        assertEquals(Outcome.WON, g.state.outcome)
        val restored = AntArtGame(spec, g.state)
        assertEquals(Outcome.WON, restored.state.outcome)
        assertEquals(RejectionReason.GAME_FINISHED, restored.dispatch("a").rejectionReason)
        assertTrue(restored.step().removals.isEmpty())
    }

    @Test
    fun `restored terminal loss state stays terminal and rejects dispatch`() {
        val spec = handSpec(1, 1, gridOf(1, 1, "2"), listOf(source("a", 1, 1)))
        val g = game(spec)
        g.dispatch("a") // art is blue, the job is red -> LOST
        assertEquals(Outcome.LOST, g.state.outcome)
        val restored = AntArtGame(spec, g.state)
        assertEquals(g.state, restored.state)
        assertEquals(Outcome.LOST, restored.state.outcome)
        // A restored loss is not recomputed into a running game.
        assertEquals(RejectionReason.GAME_FINISHED, restored.dispatch("a").rejectionReason)
        assertTrue(restored.step().removals.isEmpty())
        assertEquals(Outcome.LOST, restored.state.outcome)
    }

    @Test
    fun `restoring a state from a differently shaped level is refused`() {
        val small = handSpec(2, 1, gridOf(2, 1, "11"), listOf(source("a", 1, 2)))
        val wide = handSpec(3, 1, gridOf(3, 1, "111"), listOf(source("a", 1, 3)))
        val foreignState = AntArtGame(wide).state
        assertThrows(IllegalArgumentException::class.java) {
            AntArtGame(small, foreignState)
        }
    }

    @Test
    fun `restored state preserves a partially drained grid and jobs exactly`() {
        val spec = handSpec(3, 1, gridOf(3, 1, "111"), listOf(source("a", 1, 3)))
        val g = game(spec)
        g.dispatch("a")
        g.step()
        val snapshot = g.state
        val restored = AntArtGame(spec, snapshot)
        assertEquals(snapshot, restored.state)
        // The restored game removes the remaining pixels in the same order.
        val r1 = restored.step()
        val r2 = g.step()
        assertEquals(r2.state, r1.state)
        assertEquals(r2.removals, r1.removals)
    }
}
