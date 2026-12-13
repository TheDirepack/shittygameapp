package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrowdArenaMechanicTest {

    @Test
    fun `firing through stacked multiplier gates breaches barrier and destroys tower`() {
        var state = CrowdArenaGenerator.generate(7L, 0)
        val winGate = state.config.gates.first { it.id == "g_w1" }
        val aimX = (winGate.minX + winGate.maxX) / 2.0
        state = CrowdArenaMechanic.aim(state, aimX)
        state = CrowdArenaMechanic.setFiring(state, true)

        var sawMultipleUnits = false
        var sawBarrierOpen = false
        var restored: CrowdArenaState? = null

        repeat(450) { tick ->
            state = CrowdArenaMechanic.step(state)
            if (restored != null) {
                restored = CrowdArenaMechanic.step(restored)
                assertEquals("restore diverged at tick $tick", state, restored)
            }
            if (state.units.size >= 4) sawMultipleUnits = true
            if (state.barrierOpen) sawBarrierOpen = true
            if (tick == 60) restored = state.copy(units = state.units.toList())
        }

        assertTrue("expected units to multiply through gates", sawMultipleUnits)
        assertTrue("expected barrier to breach", sawBarrierOpen)
        assertEquals(Outcome.WON, state.outcome)
        assertEquals(0, state.targetHealth)
    }

    @Test
    fun `exhausting ammo without breaching ends lost`() {
        val config = CrowdArenaConfig(
            gates = emptyList(),
            dividers = emptyList(),
            fireIntervalTicks = 1,
            unitSpeed = 0.05,
            barrierThreshold = 5,
            targetHealth = 10,
            ammunition = 3,
        )
        var state = CrowdArenaMechanic.setFiring(CrowdArenaState(config), true)
        repeat(60) { state = CrowdArenaMechanic.step(state) }
        assertEquals(Outcome.LOST, state.outcome)
        assertEquals(3, state.barrierProgress)
        assertEquals(10, state.targetHealth)
    }
}
