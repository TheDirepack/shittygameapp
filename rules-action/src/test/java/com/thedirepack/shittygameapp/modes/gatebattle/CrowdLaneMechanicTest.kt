package com.thedirepack.shittygameapp.modes.gatebattle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CrowdLaneMechanicTest {
    private fun mechanic() = CrowdLaneMechanic(
        CrowdLaneConfig(
            lanes = 2,
            stages = 2,
            gates = listOf(CrowdLaneGate(1, 0, GateOperation.Multiply(3))),
            baseStrength = 2,
            strengthCap = 20,
            fireInterval = 2,
            barrierThreshold = 4,
            targetHealth = 2,
            ammunition = 2,
        ),
    )

    @Test
    fun `held input fires on cadence and routes through the selected lane`() {
        val mechanic = mechanic()
        val initial = mechanic.initialState()
        assertSame(initial, mechanic.aim(initial, 2))
        val firing = mechanic.setFiring(mechanic.aim(initial, 1), true)
        val first = mechanic.step(firing)
        assertEquals(listOf(CrowdLaneGroup(0, 1, 0, 2)), first.groups)
        val second = mechanic.step(first)
        assertEquals(listOf(CrowdLaneGroup(0, 1, 1, 6)), second.groups)
        val third = mechanic.step(second)
        assertEquals(CrowdLaneOutcome.WON, third.outcome)
        assertEquals(4, third.barrierProgress)
        assertEquals(0, third.targetHealth)
        assertEquals(1, third.ammunition)
        assertSame(third, mechanic.step(third))
    }

    @Test
    fun `restored input and cooldown replay identically and released trigger stops firing`() {
        val mechanic = mechanic()
        val fired = mechanic.step(mechanic.setFiring(mechanic.initialState(), true))
        val restored = fired.copy(groups = fired.groups.toList())
        assertEquals(mechanic.step(fired), mechanic.step(restored))
        val released = mechanic.setFiring(fired, false)
        val afterTwoTicks = mechanic.step(mechanic.step(released))
        assertEquals(1, afterTwoTicks.ammunition)
        assertEquals(2, afterTwoTicks.barrierProgress)
    }

    @Test
    fun `last projectile may win and exhausted empty pipeline loses`() {
        val config = CrowdLaneConfig(1, 1, emptyList(), 2, 2, 1, 0, 2, 1)
        val winning = CrowdLaneMechanic(config)
        val fired = winning.step(winning.setFiring(winning.initialState(), true))
        assertEquals(CrowdLaneOutcome.WON, winning.step(fired).outcome)
        val losing = CrowdLaneMechanic(config.copy(targetHealth = 3))
        val lastShot = losing.step(losing.setFiring(losing.initialState(), true))
        assertEquals(CrowdLaneOutcome.LOST, losing.step(lastShot).outcome)
    }
}
