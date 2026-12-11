package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GateBattleStateTest {

    private val gates = listOf(
        GateDef("g0", GateOperation.Multiply(2)),
        GateDef("g1", GateOperation.Add(3)),
    )

    private fun state(
        gates: List<GateDef> = this.gates,
        trackSlots: Int = 2,
        assigned: List<String?> = List(trackSlots) { null },
        waves: List<Int> = listOf(4),
        shotsTotal: Int = 2,
        shotsRemaining: Int = shotsTotal,
        baseStrength: Int = 2,
        cap: Int = 100,
        groups: List<InFlightGroup> = emptyList(),
        firedCount: Int = shotsTotal - shotsRemaining,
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
        firedCount = firedCount,
        outcome = outcome,
    )

    @Test
    fun `a valid running state constructs and exposes the current defense`() {
        val built = state(waves = listOf(4, 9))
        assertEquals(4, built.currentDefense)
        assertEquals(Outcome.RUNNING, built.outcome)
    }

    @Test
    fun `duplicate gate ids are rejected`() {
        val duplicated = listOf(GateDef("g0", GateOperation.Add(1)), GateDef("g0", GateOperation.Add(2)))
        assertThrows(IllegalArgumentException::class.java) { state(gates = duplicated) }
    }

    @Test
    fun `assignment size must match the track`() {
        assertThrows(IllegalArgumentException::class.java) { state(assigned = listOf("g0")) }
    }

    @Test
    fun `assignments must reference pool gates`() {
        assertThrows(IllegalArgumentException::class.java) { state(assigned = listOf("g0", "nope")) }
    }

    @Test
    fun `at most one group per slot`() {
        val groups = listOf(
            InFlightGroup("g0", 0, 2),
            InFlightGroup("g1", 0, 3),
        )
        assertThrows(IllegalArgumentException::class.java) { state(groups = groups) }
    }

    @Test
    fun `groups must sit inside the track and below the cap`() {
        assertThrows(IllegalArgumentException::class.java) {
            state(trackSlots = 2, groups = listOf(InFlightGroup("g0", 2, 2)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            state(groups = listOf(InFlightGroup("g0", 0, 101)))
        }
    }

    @Test
    fun `the cap must be at least the base strength`() {
        assertThrows(IllegalArgumentException::class.java) { state(cap = 1, baseStrength = 2) }
    }

    @Test
    fun `firedCount must equal the spent shots`() {
        assertThrows(IllegalArgumentException::class.java) {
            state(shotsTotal = 3, shotsRemaining = 2, firedCount = 0)
        }
    }

    @Test
    fun `won states must have every wave destroyed and an empty pipeline`() {
        assertThrows(IllegalArgumentException::class.java) {
            state(waves = listOf(4), outcome = Outcome.WON)
        }
        assertThrows(IllegalArgumentException::class.java) {
            state(
                waves = emptyList(),
                shotsRemaining = 0,
                groups = listOf(InFlightGroup("g0", 1, 2)),
                outcome = Outcome.WON,
            )
        }
        assertEquals(
            Outcome.WON,
            state(waves = emptyList(), shotsRemaining = 0, outcome = Outcome.WON).outcome,
        )
    }

    @Test
    fun `lost states must be out of resources with waves standing`() {
        assertThrows(IllegalArgumentException::class.java) {
            state(waves = listOf(4), shotsRemaining = 1, outcome = Outcome.LOST)
        }
        assertThrows(IllegalArgumentException::class.java) {
            state(waves = emptyList(), shotsRemaining = 0, outcome = Outcome.LOST)
        }
        assertEquals(
            Outcome.LOST,
            state(waves = listOf(4), shotsRemaining = 0, outcome = Outcome.LOST).outcome,
        )
    }

    @Test
    fun `running states must keep a way to change the outcome`() {
        assertThrows(IllegalArgumentException::class.java) {
            state(shotsTotal = 2, shotsRemaining = 0)
        }
    }

    @Test
    fun `wave defenses must be positive and bounded`() {
        assertThrows(IllegalArgumentException::class.java) { state(waves = listOf(0)) }
        assertThrows(IllegalArgumentException::class.java) { state(waves = emptyList()) }
    }
}
