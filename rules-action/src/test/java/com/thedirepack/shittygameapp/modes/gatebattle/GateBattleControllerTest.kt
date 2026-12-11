package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GateBattleControllerTest {

    private fun gatePool(vararg operations: GateOperation): List<GateDef> =
        operations.mapIndexed { index, operation -> GateDef("g$index", operation) }

    private fun state(
        gates: List<GateDef> = gatePool(GateOperation.Multiply(2), GateOperation.Add(3)),
        trackSlots: Int = 2,
        assigned: List<String?> = List(trackSlots) { null },
        waves: List<Int> = listOf(10),
        shotsTotal: Int = 3,
        shotsRemaining: Int = shotsTotal,
        baseStrength: Int = 2,
        cap: Int = 100,
        groups: List<InFlightGroup> = emptyList(),
        outcome: Outcome = Outcome.RUNNING,
    ): GateBattleState = GateBattleState(
        availableGates = gates,
        trackSlots = trackSlots,
        assignedGates = assigned,
        waveDefenses = waves,
        shotsTotal = shotsTotal,
        shotsRemaining = shotsRemaining,
        baseStrength = baseStrength,
        strengthCap = cap,
        groups = groups,
        firedCount = shotsTotal - shotsRemaining,
        outcome = outcome,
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

    private fun controller(initial: GateBattleState): GameController<GateBattleState, GateBattleAction, GateBattleChange> =
        GateBattleMode().create(level(initial))

    // --- gate selection -----------------------------------------------------

    @Test
    fun `assigning a gate stores it and leaves prior states untouched`() {
        val controller = controller(state())
        val before = controller.state
        val result = controller.dispatch(GateBattleAction.AssignGate(0, "g0"))
        assertTrue(result.accepted)
        assertEquals("g0", result.state.assignedGates[0])
        assertEquals(null, before.assignedGates[0])
        assertSame(result.state, controller.state)
    }

    @Test
    fun `assigning to out-of-bounds slots is rejected atomically`() {
        val controller = controller(state(trackSlots = 2))
        for (slot in listOf(-1, 2, 99)) {
            val before = controller.state
            val result = controller.dispatch(GateBattleAction.AssignGate(slot, "g0"))
            assertFalse(result.accepted)
            assertEquals(GateBattleController.REJECTION_SLOT_OUT_OF_BOUNDS, result.rejectionCode)
            assertSame(before, result.state)
        }
    }

    @Test
    fun `assigning an unknown gate id is rejected atomically`() {
        val controller = controller(state())
        val before = controller.state
        val result = controller.dispatch(GateBattleAction.AssignGate(0, "nope"))
        assertFalse(result.accepted)
        assertEquals(GateBattleController.REJECTION_UNKNOWN_GATE, result.rejectionCode)
        assertSame(before, result.state)
    }

    @Test
    fun `clearing a gate empties the slot and out-of-bounds clears are rejected`() {
        val controller = controller(state(assigned = listOf("g0", null)))
        val cleared = controller.dispatch(GateBattleAction.ClearGate(0))
        assertTrue(cleared.accepted)
        assertEquals(null, cleared.state.assignedGates[0])
        val before = controller.state
        val rejected = controller.dispatch(GateBattleAction.ClearGate(5))
        assertFalse(rejected.accepted)
        assertEquals(GateBattleController.REJECTION_SLOT_OUT_OF_BOUNDS, rejected.rejectionCode)
        assertSame(before, rejected.state)
    }

    // --- firing intents -----------------------------------------------------

    @Test
    fun `firing consumes a shot and enters the entrance slot`() {
        val controller = controller(state(baseStrength = 2))
        val result = controller.dispatch(GateBattleAction.Fire)
        assertTrue(result.accepted)
        assertEquals(2, result.state.shotsRemaining)
        assertEquals(1, result.state.firedCount)
        assertEquals(listOf(InFlightGroup("g0", 0, 2)), result.state.groups)
    }

    @Test
    fun `firing is rejected while the entrance slot is occupied`() {
        val controller = controller(state())
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val before = controller.state
        val result = controller.dispatch(GateBattleAction.Fire)
        assertFalse(result.accepted)
        assertEquals(GateBattleController.REJECTION_ENTRANCE_OCCUPIED, result.rejectionCode)
        assertSame(before, result.state)
        assertEquals(1, controller.state.groups.size)
    }

    @Test
    fun `firing with no shots is rejected atomically`() {
        val controller = controller(
            state(
                shotsTotal = 3,
                shotsRemaining = 0,
                groups = listOf(InFlightGroup("g9", 1, 2)),
            ),
        )
        val before = controller.state
        val result = controller.dispatch(GateBattleAction.Fire)
        assertFalse(result.accepted)
        assertEquals(GateBattleController.REJECTION_NO_SHOTS, result.rejectionCode)
        assertSame(before, result.state)
    }

    @Test
    fun `firing is legal once the entrance frees up on a later slot`() {
        val controller = controller(state())
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        controller.step()
        val second = controller.dispatch(GateBattleAction.Fire)
        assertTrue(second.accepted)
        assertEquals(2, second.state.groups.size)
        assertEquals(1, second.state.groups.count { it.slot == 0 })
    }

    // --- ticks ---------------------------------------------------------------

    @Test
    fun `a tick applies gates in slot order as groups leave slots`() {
        val controller = controller(state(assigned = listOf("g0", "g1")))
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val firstTick = controller.step()
        assertEquals(listOf<GateBattleChange>(GateBattleChange.GroupAdvanced("g0", 0, 1, 4)), firstTick.changes)
        assertEquals(listOf(InFlightGroup("g0", 1, 4)), firstTick.state.groups)
        assertEquals(1L, firstTick.state.tick)
    }

    @Test
    fun `the exit group resolves before groups behind it advance`() {
        val controller = controller(state(assigned = listOf("g0", "g1")))
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        controller.step()
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val secondTick = controller.step()
        assertEquals(
            listOf(
                GateBattleChange.DamageDealt("g0", 0, 7, 3),
                GateBattleChange.GroupAdvanced("g1", 0, 1, 4),
            ),
            secondTick.changes,
        )
        assertEquals(listOf(3), secondTick.state.waveDefenses)
        assertEquals(7L, secondTick.state.damageDealt)
        assertEquals(2L, secondTick.state.tick)
    }

    @Test
    fun `a group damages exactly once and excess is not carried to the next wave`() {
        val controller = controller(
            state(
                trackSlots = 1,
                gates = gatePool(GateOperation.Add(0)),
                waves = listOf(3, 4),
                shotsTotal = 2,
                baseStrength = 5,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val first = controller.step()
        assertEquals(
            listOf(
                GateBattleChange.DamageDealt("g0", 0, 3, 0),
                GateBattleChange.WaveDestroyed(0),
            ),
            first.changes,
        )
        assertEquals(listOf(4), first.state.waveDefenses)
        assertEquals(1, first.state.wavesDestroyed)
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val second = controller.step()
        assertEquals(
            listOf(
                GateBattleChange.DamageDealt("g1", 1, 4, 0),
                GateBattleChange.WaveDestroyed(1),
                GateBattleChange.GameWon,
            ),
            second.changes,
        )
        assertEquals(Outcome.WON, second.state.outcome)
        assertEquals(7L, second.state.damageDealt)
        assertTrue(second.state.groups.isEmpty())
    }

    @Test
    fun `zero-strength groups dissolve without damage and can lose in the same tick`() {
        val controller = controller(
            state(
                trackSlots = 1,
                gates = gatePool(GateOperation.Add(-1)),
                assigned = listOf("g0"),
                waves = listOf(5),
                shotsTotal = 1,
                baseStrength = 1,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val result = controller.step()
        assertEquals(
            listOf(
                GateBattleChange.GroupDissolved("g0", 0),
                GateBattleChange.GameLost,
            ),
            result.changes,
        )
        assertEquals(Outcome.LOST, result.state.outcome)
        assertEquals(0L, result.state.damageDealt)
        assertEquals(1, result.state.dissolvedCount)
        assertEquals(listOf(5), result.state.waveDefenses)
    }

    @Test
    fun `division below one dissolves the group`() {
        val controller = controller(
            state(
                trackSlots = 1,
                gates = gatePool(GateOperation.Divide(2)),
                assigned = listOf("g0"),
                waves = listOf(5),
                shotsTotal = 1,
                baseStrength = 1,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val result = controller.step()
        assertEquals(GateBattleChange.GroupDissolved("g0", 0), result.changes.first())
        assertEquals(Outcome.LOST, result.state.outcome)
    }

    @Test
    fun `division truncates toward zero rather than rounding up`() {
        val controller = controller(
            state(
                trackSlots = 1,
                gates = gatePool(GateOperation.Divide(2)),
                waves = listOf(2),
                shotsTotal = 1,
                baseStrength = 5,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val result = controller.step()
        assertEquals(GateBattleChange.DamageDealt("g0", 0, 2, 0), result.changes.first())
        assertEquals(Outcome.WON, result.state.outcome)
    }

    @Test
    fun `strength is capped at the configured cap`() {
        val controller = controller(
            state(
                trackSlots = 1,
                gates = gatePool(GateOperation.Multiply(3)),
                assigned = listOf("g0"),
                waves = listOf(500),
                shotsTotal = 1,
                baseStrength = 50,
                cap = 100,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val result = controller.step()
        assertEquals(GateBattleChange.DamageDealt("g0", 0, 100, 400), result.changes.first())
        assertEquals(100L, result.state.damageDealt)
    }

    @Test
    fun `reassigning a slot mid-flight applies the new gate on the next advance`() {
        val controller = controller(
            state(
                gates = gatePool(GateOperation.Multiply(2), GateOperation.Add(10)),
                assigned = listOf("g0", null),
                waves = listOf(100),
                shotsTotal = 3,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        controller.step()
        val reassigned = controller.dispatch(GateBattleAction.AssignGate(1, "g1"))
        assertTrue(reassigned.accepted)
        assertEquals(listOf("g0", "g1"), reassigned.state.assignedGates)
        val result = controller.step()
        assertEquals(GateBattleChange.DamageDealt("g0", 0, 14, 86), result.changes.first())
    }

    @Test
    fun `an idle tick with nothing in flight just advances the tick`() {
        val controller = controller(state(shotsTotal = 1))
        val result = controller.step()
        assertTrue(result.changes.isEmpty())
        assertEquals(1L, result.state.tick)
        assertEquals(Outcome.RUNNING, result.state.outcome)
    }

    // --- end conditions ------------------------------------------------------

    @Test
    fun `a last exact shot wins over the simultaneous out-of-resources condition`() {
        val controller = controller(
            state(
                trackSlots = 1,
                waves = listOf(3),
                shotsTotal = 1,
                baseStrength = 3,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val result = controller.step()
        assertEquals(Outcome.WON, result.state.outcome)
        assertEquals(GateBattleChange.GameWon, result.changes.last())
        assertFalse(result.changes.any { it is GateBattleChange.GameLost })
        assertEquals(0, result.state.shotsRemaining)
        assertTrue(result.state.groups.isEmpty())
    }

    @Test
    fun `out of shots with nothing in flight and waves standing loses`() {
        val controller = controller(
            state(
                trackSlots = 1,
                waves = listOf(5),
                shotsTotal = 1,
                baseStrength = 2,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val result = controller.step()
        assertEquals(Outcome.LOST, result.state.outcome)
        assertEquals(GateBattleChange.GameLost, result.changes.last())
        assertEquals(listOf(3), result.state.waveDefenses)
    }

    @Test
    fun `terminal states reject every gameplay action without mutation`() {
        val controller = controller(
            state(
                trackSlots = 1,
                waves = listOf(2),
                shotsTotal = 1,
                baseStrength = 2,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val won = controller.step()
        assertEquals(Outcome.WON, won.state.outcome)

        for (action in listOf(
            GateBattleAction.Fire,
            GateBattleAction.AssignGate(0, "g0"),
            GateBattleAction.ClearGate(0),
        )) {
            val before = controller.state
            val result = controller.dispatch(action)
            assertFalse(result.accepted)
            assertEquals(GateBattleController.REJECTION_FINISHED, result.rejectionCode)
            assertSame(before, result.state)
        }
        val step = controller.step()
        assertSame(won.state, step.state)
        assertTrue(step.changes.isEmpty())
    }

    @Test
    fun `terminal steps after a loss are also no-ops`() {
        val controller = controller(
            state(
                trackSlots = 1,
                gates = gatePool(GateOperation.Add(-1)),
                waves = listOf(5),
                shotsTotal = 1,
                baseStrength = 1,
            ),
        )
        assertTrue(controller.dispatch(GateBattleAction.Fire).accepted)
        val lost = controller.step()
        assertEquals(Outcome.LOST, lost.state.outcome)
        val step = controller.step()
        assertSame(lost.state, step.state)
        assertTrue(step.changes.isEmpty())
    }
}
