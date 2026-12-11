package com.thedirepack.shittygameapp.mechanics.transport

import org.junit.Assert.assertEquals
import org.junit.Test

class SynchronousTransportMechanicTest {
    private val mechanic = SynchronousTransportMechanic()

    @Test
    fun `full ring advances synchronously without duplication`() {
        val state = TransportState(
            TransportPath(3),
            listOf(
                TransportItem("a", 1, 0),
                TransportItem("b", 2, 1),
                TransportItem("c", 3, 2),
            ),
        )
        val result = mechanic.advance(state)
        assertEquals(listOf(1, 2, 0), result.state.items.map { it.position })
        assertEquals(listOf("a", "b", "c"), result.state.items.map { it.id })
        assertEquals(3, result.changes.size)
        assertEquals(3, result.state.items.map { it.position }.distinct().size)
        assertEquals(listOf("a", "b", "c"), state.items.map { it.id })
    }

    @Test
    fun `non loop stops at the final slot`() {
        val state = TransportState(
            TransportPath(3, loop = false),
            listOf(TransportItem("a", 1, 0), TransportItem("b", 2, 2)),
        )
        val first = mechanic.advance(state)
        assertEquals(listOf(1, 2), first.state.items.map { it.position })
        assertEquals(1, first.changes.size)
        val second = mechanic.advance(first.state)
        assertEquals(first.state, second.state)
        assertEquals(0, second.changes.size)
    }

    @Test
    fun `one slot loop reports a self move without changing position`() {
        val state = TransportState(TransportPath(1), listOf(TransportItem("a", 1, 0)))
        val result = mechanic.advance(state)
        assertEquals(0, result.state.items.single().position)
        assertEquals(TransportChange("a", 0, 0), result.changes.single())
    }
}
