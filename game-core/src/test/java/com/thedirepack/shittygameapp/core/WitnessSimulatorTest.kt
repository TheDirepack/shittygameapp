package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Witness replay is the canonical solvability proof: the simulation runs the level's own
 * witness through the authoritative controller and reports the terminal outcome.
 */
class WitnessSimulatorTest {

    private val simulator = WitnessSimulator<WalkState, WalkAction, WalkController> { Walk.controller(it) }

    @Test
    fun `a winning witness reports a proven win`() {
        val report = simulator.simulate(
            Walk.level(0, 2, 5).copy(
                witness = listOf(
                    GameWitnessStep.Action(WalkAction.Right),
                    GameWitnessStep.Action(WalkAction.Right),
                ),
            ),
        )
        assertEquals(SimulationOutcome.WON, report.outcome)
        assertTrue(report.isProvenWin)
        assertEquals(2, report.actionCount)
        assertEquals(0, report.workCount)
    }

    @Test
    fun `a rejected witness step reports an unproven run`() {
        val report = simulator.simulate(
            Walk.level(0, 2, 5).copy(
                witness = listOf(
                    GameWitnessStep.Action(WalkAction.Right),
                    GameWitnessStep.Action(WalkAction.Right),
                    GameWitnessStep.Action(WalkAction.Right),
                ),
            ),
        )
        assertEquals(SimulationOutcome.RUNNING, report.outcome)
        assertFalse(report.isProvenWin)
        assertTrue("a rejected witness is a defect, proven either way", report.searchExhausted)
    }

    @Test
    fun `work steps are counted separately from actions`() {
        val report = simulator.simulate(
            Walk.level(0, 1, 5).copy(
                witness = listOf(
                    GameWitnessStep.Action(WalkAction.Right),
                    GameWitnessStep.Work,
                    GameWitnessStep.Work,
                ),
            ),
        )
        assertEquals(1, report.actionCount)
        assertEquals(2, report.workCount)
        assertEquals(SimulationOutcome.WON, report.outcome)
    }

    @Test
    fun `a losing witness reports the loss`() {
        val report = simulator.simulate(
            Walk.level(0, 1, 5).copy(
                witness = listOf(
                    GameWitnessStep.Action(WalkAction.Left),
                    GameWitnessStep.Action(WalkAction.Left),
                    GameWitnessStep.Action(WalkAction.Left),
                    GameWitnessStep.Action(WalkAction.Left),
                    GameWitnessStep.Action(WalkAction.Left),
                ),
            ),
        )
        assertEquals(SimulationOutcome.LOST, report.outcome)
        assertTrue(report.isProvenDeadEnd)
    }
}