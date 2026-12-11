package com.thedirepack.shittygameapp.modes.gatebattle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GateMathTest {

    private fun gate(operation: GateOperation) = GateDef("gx", operation)

    @Test
    fun `an empty slot is the identity`() {
        assertEquals(7, GateMath.process(7, null, cap = 100))
    }

    @Test
    fun `add applies its delta`() {
        assertEquals(10, GateMath.process(7, gate(GateOperation.Add(3)), 100))
        assertEquals(4, GateMath.process(7, gate(GateOperation.Add(-3)), 100))
    }

    @Test
    fun `multiply scales the strength`() {
        assertEquals(21, GateMath.process(7, gate(GateOperation.Multiply(3)), 100))
        assertEquals(0, GateMath.process(7, gate(GateOperation.Multiply(0)), 100))
    }

    @Test
    fun `divide truncates toward zero - the defined rounding`() {
        assertEquals(3, GateMath.process(7, gate(GateOperation.Divide(2)), 100))
        assertEquals(2, GateMath.process(5, gate(GateOperation.Divide(2)), 100))
        assertEquals(0, GateMath.process(1, gate(GateOperation.Divide(2)), 100))
        assertEquals(5, GateMath.process(5, gate(GateOperation.Divide(1)), 100))
    }

    @Test
    fun `results are clamped to the strength cap`() {
        assertEquals(100, GateMath.process(50, gate(GateOperation.Multiply(3)), 100))
        assertEquals(100, GateMath.process(50, gate(GateOperation.Add(200)), 100))
        assertEquals(1_000, GateMath.process(900, gate(GateOperation.Add(500)), 1_000))
    }

    @Test
    fun `strength never goes negative - zero is the dissolve signal`() {
        assertEquals(0, GateMath.process(1, gate(GateOperation.Add(-100)), 100))
        assertEquals(0, GateMath.process(3, gate(GateOperation.Multiply(0)), 100))
        assertEquals(0, GateMath.process(3, gate(GateOperation.Divide(4)), 100))
    }

    @Test
    fun `operation operands are bounded`() {
        assertThrows(IllegalArgumentException::class.java) { GateOperation.Multiply(-1) }
        assertThrows(IllegalArgumentException::class.java) { GateOperation.Multiply(1_001) }
        assertThrows(IllegalArgumentException::class.java) { GateOperation.Divide(0) }
        assertThrows(IllegalArgumentException::class.java) { GateOperation.Add(1_001) }
        assertThrows(IllegalArgumentException::class.java) { GateOperation.Add(-1_001) }
    }
}
