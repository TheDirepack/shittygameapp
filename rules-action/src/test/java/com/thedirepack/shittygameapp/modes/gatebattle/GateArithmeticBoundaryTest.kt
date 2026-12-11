package com.thedirepack.shittygameapp.modes.gatebattle

import org.junit.Assert.assertEquals
import org.junit.Test

class GateArithmeticBoundaryTest {
    @Test
    fun `legal maximum operands clamp and divide without overflow`() {
        val cap = GateBattleState.MAX_STRENGTH_CAP
        assertEquals(cap, GateMath.process(cap, GateDef("m", GateOperation.Multiply(1000)), cap))
        assertEquals(cap, GateMath.process(cap, GateDef("a", GateOperation.Add(1000)), cap))
        assertEquals(0, GateMath.process(999, GateDef("s", GateOperation.Add(-1000)), cap))
        assertEquals(99, GateMath.process(99999, GateDef("d", GateOperation.Divide(1000)), cap))
    }
}
