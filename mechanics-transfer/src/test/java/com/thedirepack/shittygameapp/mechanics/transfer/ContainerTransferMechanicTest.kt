package com.thedirepack.shittygameapp.mechanics.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ContainerTransferMechanicTest {
    private val mechanic = ContainerTransferMechanic()
    private val allowAll = object : TransferPolicy<Int> {
        override fun canTransfer(item: Int, source: Container<Int>, destination: Container<Int>): Boolean = true
    }

    @Test
    fun `full transfer conserves items and source order`() {
        val source = Container("s", listOf(1, 2, 3), 4)
        val destination = Container("d", listOf(4), 4)
        val result = mechanic.transfer(source, destination, 2, allowAll)
        assertTrue(result.accepted)
        assertEquals(listOf(3), result.source.contents)
        assertEquals(listOf(4, 1, 2), result.destination.contents)
        assertEquals(listOf(1, 2), result.moved)
        assertEquals(listOf(1, 2, 3), source.contents)
        assertEquals(listOf(4), destination.contents)
    }

    @Test
    fun `partial transfer moves only available capacity`() {
        val result = mechanic.transfer(
            Container("s", listOf(1, 2, 3), 3),
            Container("d", listOf(4, 5), 3),
            2,
            allowAll,
        )
        assertTrue(result.accepted)
        assertEquals(listOf(2, 3), result.source.contents)
        assertEquals(listOf(4, 5, 1), result.destination.contents)
        assertEquals(listOf(1), result.moved)
    }

    @Test
    fun `all or nothing policy rejects partial without mutation`() {
        val policy = object : TransferPolicy<Int> {
            override fun canTransfer(item: Int, source: Container<Int>, destination: Container<Int>) = true
            override fun allowPartialTransfer() = false
        }
        val source = Container("s", listOf(1, 2), 2)
        val destination = Container("d", listOf(3), 2)
        val result = mechanic.transfer(source, destination, 2, policy)
        assertFalse(result.accepted)
        assertEquals("PARTIAL_NOT_ALLOWED", result.rejectionCode)
        assertSame(source, result.source)
        assertSame(destination, result.destination)
    }

    @Test
    fun `rejection matrix is atomic`() {
        val cases = listOf(
            Triple(Container("x", listOf(1), 1), Container("x", emptyList<Int>(), 1), "SAME_ENDPOINT"),
            Triple(Container("s", listOf(1), 1), Container("d", emptyList<Int>(), 0), "DESTINATION_FULL"),
        )
        for ((source, destination, code) in cases) {
            val result = mechanic.transfer(source, destination, 1, allowAll)
            assertFalse(result.accepted)
            assertEquals(code, result.rejectionCode)
            assertSame(source, result.source)
            assertSame(destination, result.destination)
        }
        val source = Container("s", listOf(1, 2), 2)
        assertEquals("INVALID_AMOUNT", mechanic.transfer(source, Container("d", emptyList<Int>(), 2), 0, allowAll).rejectionCode)
        assertEquals("INSUFFICIENT_CONTENT", mechanic.transfer(source, Container("d", emptyList<Int>(), 2), 3, allowAll).rejectionCode)
    }

    @Test
    fun `compatibility is a pure game policy`() {
        val evensOnly = object : TransferPolicy<Int> {
            override fun canTransfer(item: Int, source: Container<Int>, destination: Container<Int>) = item % 2 == 0
        }
        val result = mechanic.transfer(Container("s", listOf(1, 2), 2), Container("d", emptyList<Int>(), 2), 1, evensOnly)
        assertFalse(result.accepted)
        assertEquals("INCOMPATIBLE", result.rejectionCode)
    }
}
