package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bounded search proves solvability without a witness (or proves a dead end),
 * which is what generation-time verification needs when no witness exists.
 */
class BoundedActionSearchTest {

    @Test
    fun `finds the shortest winning script`() {
        val search = BoundedActionSearch(Walk.space, nodeBudget = 500)
        val report = search.search(Walk.level(0, 2, 6).initialState)
        assertEquals(SimulationOutcome.WON, report.outcome)
        assertEquals(2, report.actionCount)
        assertTrue(report.steps.all { it is GameWitnessStep.Action })
    }

    @Test
    fun `proves a dead end within the budget`() {
        val search = BoundedActionSearch(Walk.space, nodeBudget = 200)
        val report = search.search(Walk.level(0, 2, 1).initialState)
        // The start position is running, so the exhausted search reports RUNNING with
        // exhaustion; "no win exists" is carried by isProvenDeadEnd.
        assertEquals(SimulationOutcome.RUNNING, report.outcome)
        assertTrue(report.isProvenDeadEnd)
        assertTrue("an exhaustive search of a losing space reports exhaustion", report.searchExhausted)
    }

    @Test
    fun `a truncated search proves nothing`() {
        val search = BoundedActionSearch(Walk.space, nodeBudget = 1)
        val report = search.search(Walk.level(0, 40, 60).initialState)
        assertEquals(SimulationOutcome.BUDGET_EXHAUSTED, report.outcome)
        assertFalse(report.isProvenWin)
        assertFalse(report.isProvenDeadEnd)
        assertFalse(report.searchExhausted)
    }

    @Test
    fun `an already won level needs no script`() {
        val search = BoundedActionSearch(Walk.space, nodeBudget = 10)
        val report = search.search(WalkState(2, 2, 5, Outcome.WON))
        assertEquals(SimulationOutcome.WON, report.outcome)
        assertTrue(report.steps.isEmpty())
    }

    @Test
    fun `search is deterministic for the same space`() {
        val first = BoundedActionSearch(Walk.space, 500).search(Walk.level(0, 3, 9).initialState)
        val second = BoundedActionSearch(Walk.space, 500).search(Walk.level(0, 3, 9).initialState)
        assertEquals(first, second)
    }

    @Test
    fun `a negative node budget is rejected`() {
        val ex = runCatching { BoundedActionSearch(Walk.space, nodeBudget = 0) }.exceptionOrNull()
        assertTrue(ex is IllegalArgumentException)
    }
}