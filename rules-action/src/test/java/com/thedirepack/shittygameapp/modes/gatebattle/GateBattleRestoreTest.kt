package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GateBattleRestoreTest {

    private val gates = listOf(
        GateDef("g0", GateOperation.Multiply(2)),
        GateDef("g1", GateOperation.Add(3)),
    )

    private fun level(initial: GateBattleState): GameLevel<GateBattleState, GateBattleAction> =
        GameLevel(
            gameId = "gate_battle",
            rulesVersion = 1,
            generatorId = "gate_battle",
            generatorVersion = 1,
            seed = 42L,
            levelIndex = 0,
            initialState = initial,
            witness = emptyList(),
        )

    private fun midGameState(): GateBattleState = GateBattleState(
        availableGates = gates,
        trackSlots = 2,
        assignedGates = listOf("g0", "g1"),
        waveDefenses = listOf(10, 8),
        shotsTotal = 4,
        shotsRemaining = 4,
        baseStrength = 2,
        strengthCap = 100,
    )

    /** Fire and advance the first group into the last slot, fire the second. */
    private val phaseA: List<GameWitnessStep<GateBattleAction>> = listOf(
        GameWitnessStep.Action(GateBattleAction.Fire),
        GameWitnessStep.Work,
        GameWitnessStep.Action(GateBattleAction.Fire),
        GameWitnessStep.Work,
    )

    /** Finish the game from the mid-game state. */
    private val phaseB: List<GameWitnessStep<GateBattleAction>> = listOf(
        GameWitnessStep.Action(GateBattleAction.Fire),
        GameWitnessStep.Work,
        GameWitnessStep.Action(GateBattleAction.Fire),
        GameWitnessStep.Work,
        GameWitnessStep.Work,
    )

    private fun run(
        controller: GameController<GateBattleState, GateBattleAction, GateBattleChange>,
        steps: List<GameWitnessStep<GateBattleAction>>,
    ): List<GateBattleChange> {
        val changes = mutableListOf<GateBattleChange>()
        for (step in steps) {
            when (step) {
                is GameWitnessStep.Action -> assertTrue(controller.dispatch(step.action).accepted)
                GameWitnessStep.Work -> changes += controller.step().changes
            }
        }
        return changes
    }

    @Test
    fun `restoring without a state uses the level initial state`() {
        val initial = midGameState()
        val controller = GateBattleMode().create(level(initial))
        assertSame(initial, controller.state)
    }

    @Test
    fun `a restored state is used exactly as supplied`() {
        val mode = GateBattleMode()
        val first = GateBattleMode().create(level(midGameState()))
        run(first, phaseA)
        val midGame = first.state
        assertEquals(2L, midGame.tick)
        assertEquals(listOf(InFlightGroup("g1", 1, 4)), midGame.groups)

        val restored = mode.create(level(midGameState()), midGame)
        assertSame(midGame, restored.state)
    }

    @Test
    fun `restore preserves all future behavior exactly`() {
        val mode = GateBattleMode()
        val uninterrupted = GateBattleMode().create(level(midGameState()))
        run(uninterrupted, phaseA)
        val midGame = uninterrupted.state
        val finalChanges = run(uninterrupted, phaseB)
        val uninterruptedFinal = uninterrupted.state
        assertEquals(Outcome.WON, uninterruptedFinal.outcome)

        val restored = mode.create(level(midGameState()), midGame)
        val restoredChanges = run(restored, phaseB)
        val restoredFinal = restored.state

        assertEquals(uninterruptedFinal, restoredFinal)
        assertEquals(finalChanges, restoredChanges)
        assertEquals(uninterruptedFinal.tick, restoredFinal.tick)
        assertEquals(uninterruptedFinal.damageDealt, restoredFinal.damageDealt)
    }

    @Test
    fun `terminal won states restore without recomputation`() {
        val mode = GateBattleMode()
        val controller = GateBattleMode().create(level(midGameState()))
        run(controller, phaseA + phaseB)
        val won = controller.state
        assertEquals(Outcome.WON, won.outcome)

        val restored = mode.create(level(midGameState()), won)
        assertSame(won, restored.state)
        val step = restored.step()
        assertSame(won, step.state)
        assertTrue(step.changes.isEmpty())
        val rejected = restored.dispatch(GateBattleAction.Fire)
        assertFalse(rejected.accepted)
        assertEquals(GateBattleController.REJECTION_FINISHED, rejected.rejectionCode)
        assertSame(won, rejected.state)
    }

    @Test
    fun `terminal lost states restore without recomputation`() {
        val mode = GateBattleMode()
        val controller = GateBattleMode().create(
            level(
                GateBattleState(
                    availableGates = gates,
                    trackSlots = 1,
                    assignedGates = listOf(null),
                    waveDefenses = listOf(5),
                    shotsTotal = 1,
                    shotsRemaining = 1,
                    baseStrength = 2,
                    strengthCap = 100,
                ),
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val lost = controller.step().state
        assertEquals(Outcome.LOST, lost.outcome)

        val restored = mode.create(level(midGameState()), lost)
        assertSame(lost, restored.state)
        val step = restored.step()
        assertSame(lost, step.state)
        assertTrue(step.changes.isEmpty())
        val rejected = restored.dispatch(GateBattleAction.AssignGate(0, "g0"))
        assertFalse(rejected.accepted)
        assertEquals(GateBattleController.REJECTION_FINISHED, rejected.rejectionCode)
        assertSame(lost, rejected.state)
    }
}
