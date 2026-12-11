package com.thedirepack.shittygameapp.mechanics.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial sweep over the canonical container transfer: atomic rejection
 * precedence, capacity and amount boundaries, conservation of contents and
 * order, and two distinct consumer policies driving one mechanic instance.
 * Neither policy may leak into the mechanic: compatibility and partial-move
 * legality stay policy decisions.
 */
class ContainerTransferMechanicInvariantsTest {

    private val mechanic = ContainerTransferMechanic()

    /** Consumer A: everything moves anywhere, partial moves allowed. */
    private val permissive = object : TransferPolicy<Int> {
        override fun canTransfer(item: Int, source: Container<Int>, destination: Container<Int>): Boolean = true
    }

    /** Consumer B: destination may only hold even numbers, partial moves allowed. */
    private val evensOnly = object : TransferPolicy<Int> {
        override fun canTransfer(item: Int, source: Container<Int>, destination: Container<Int>): Boolean = item % 2 == 0
    }

    /** Consumer C: all-or-nothing destination that refuses odd cargo. */
    private val strict = object : TransferPolicy<Int> {
        override fun canTransfer(item: Int, source: Container<Int>, destination: Container<Int>): Boolean = item % 2 == 0
        override fun allowPartialTransfer(): Boolean = false
    }

    @Test
    fun `accepted transfers are fresh containers and the endpoints are untouched`() {
        val source = Container("s", listOf(1, 2, 3, 4), 4)
        val destination = Container("d", listOf(9), 4)
        val result = mechanic.transfer(source, destination, 2, permissive)
        assertTrue(result.accepted)
        assertNotSame("source was mutated in place", source, result.source)
        assertNotSame("destination was mutated in place", destination, result.destination)
        assertNotSame("moved list aliases the source", source.contents, result.moved)
        assertEquals(listOf(1, 2, 3, 4), source.contents)
        assertEquals(listOf(9), destination.contents)
    }

    @Test
    fun `contents and order are conserved across every capacity and amount boundary`() {
        data class Case(val source: List<Int>, val sourceCapacity: Int, val destination: List<Int>, val destinationCapacity: Int, val count: Int)

        val cases = listOf(
            Case(listOf(1, 2, 3), 3, listOf(4), 3, 1), // exact single
            Case(listOf(1, 2, 3), 3, listOf(4), 3, 3), // exactly everything
            Case(listOf(1, 2, 3), 3, listOf(4, 5), 3, 2), // exactly the free capacity
            Case(listOf(1, 2, 3), 3, listOf(4, 5), 3, 3), // one past the free capacity, partial allowed
            Case(listOf(1, 2, 3), 3, emptyList<Int>(), 0, 1), // zero-capacity destination
            Case(listOf(1, 2, 3), 3, listOf(4, 5), 3, 4), // more than the source holds
            Case(listOf(1, 2, 3), 3, listOf(4, 5), 3, 0), // zero amount
            Case(listOf(1, 2, 3), 3, listOf(4, 5), 3, -2), // negative amount
        )
        for ((index, case) in cases.withIndex()) {
            val source = Container("s$index", case.source, case.sourceCapacity)
            val destination = Container("d$index", case.destination, case.destinationCapacity)
            val result = mechanic.transfer(source, destination, case.count, permissive)
            val before = source.contents + destination.contents
            if (result.accepted) {
                assertEquals("case $index: moved must be the head of the source", source.contents.take(result.moved.size), result.moved)
                assertEquals("case $index: destination appends in source order", destination.contents + result.moved, result.destination.contents)
                assertEquals("case $index: source keeps its tail", source.contents.drop(result.moved.size), result.source.contents)
                assertTrue("case $index: destination capacity exceeded", result.destination.contents.size <= result.destination.capacity)
                val after = result.source.contents + result.destination.contents
                assertEquals("case $index: contents must be conserved", before.sorted(), after.sorted())
                // Head-to-tail move keeps the relative order inside each endpoint.
                assertEquals("case $index: source order preserved", source.contents.drop(result.moved.size), result.source.contents)
            } else {
                assertSame("case $index: rejected source must be the input instance", source, result.source)
                assertSame("case $index: rejected destination must be the input instance", destination, result.destination)
                assertEquals("case $index: rejected move must be empty", emptyList<Int>(), result.moved)
                assertEquals("case $index: contents changed on rejection", before, source.contents + destination.contents)
            }
        }
    }

    @Test
    fun `rejection precedence is stable and matches the documented order`() {
        // SAME_ENDPOINT beats everything, and is decided by id, not identity.
        val identical = Container("same", listOf(1), 2)
        val other = Container("same", listOf(9, 9), 2)
        assertEquals(
            "SAME_ENDPOINT",
            mechanic.transfer(identical, other, 0, permissive).rejectionCode,
        )
        assertEquals(
            "SAME_ENDPOINT",
            mechanic.transfer(other, identical, 99, permissive).rejectionCode,
        )

        // INVALID_AMOUNT beats INSUFFICIENT_CONTENT.
        val source = Container("s", listOf(1), 1)
        assertEquals("INVALID_AMOUNT", mechanic.transfer(source, Container("d", emptyList<Int>(), 1), 0, permissive).rejectionCode)
        assertEquals("INVALID_AMOUNT", mechanic.transfer(source, Container("d", emptyList<Int>(), 1), -1, permissive).rejectionCode)

        // INSUFFICIENT_CONTENT beats INCOMPATIBLE.
        val empty = Container("s", emptyList<Int>(), 3)
        assertEquals("INSUFFICIENT_CONTENT", mechanic.transfer(empty, Container("d", emptyList<Int>(), 3), 1, evensOnly).rejectionCode)

        // INCOMPATIBLE beats DESTINATION_FULL: a full odd-only destination still
        // reports the incompatible cargo, exactly as the documented order says.
        assertEquals(
            "INCOMPATIBLE",
            mechanic.transfer(Container("s", listOf(1), 1), Container("d", listOf(3), 1), 1, evensOnly).rejectionCode,
        )
        // A full destination with compatible cargo reports DESTINATION_FULL.
        assertEquals(
            "DESTINATION_FULL",
            mechanic.transfer(Container("s", listOf(2), 1), Container("d", listOf(4), 1), 1, evensOnly).rejectionCode,
        )
        // Zero free capacity with more requested than fits: DESTINATION_FULL before partial policy.
        assertEquals(
            "DESTINATION_FULL",
            mechanic.transfer(Container("s", listOf(2), 1), Container("d", listOf(4), 1), 1, evensOnly).rejectionCode,
        )

        // PARTIAL_NOT_ALLOWED only when a partial move would otherwise apply.
        val partial = mechanic.transfer(Container("s", listOf(2, 4), 2), Container("d", listOf(6), 2), 2, strict)
        assertFalse(partial.accepted)
        assertEquals("PARTIAL_NOT_ALLOWED", partial.rejectionCode)
        // The same move under the permissive consumer succeeds partially.
        val allowed = mechanic.transfer(Container("s", listOf(2, 4), 2), Container("d", listOf(6), 2), 2, permissive)
        assertTrue(allowed.accepted)
        assertEquals(listOf(6, 2), allowed.destination.contents)
    }

    @Test
    fun `policies see the original endpoints and never leak into the mechanic`() {
        val source = Container("s", listOf(2, 3), 2)
        val destination = Container("d", listOf(6), 2)
        val seen = mutableListOf<Triple<Int, String, String>>()
        val spy = object : TransferPolicy<Int> {
            override fun canTransfer(item: Int, source: Container<Int>, destination: Container<Int>): Boolean {
                seen += Triple(item, source.id, destination.id)
                return true
            }
        }
        val result = mechanic.transfer(source, destination, 2, spy)
        assertTrue(result.accepted)
        assertEquals(
            listOf(Triple(2, "s", "d"), Triple(3, "s", "d")),
            seen.map { (item, s, d) -> Triple(item, s, d) },
        )
        // The policy consulted the head of the source only, in source order.
        assertEquals(listOf(2, 3), seen.map { it.first })
        // One mechanic instance serves every consumer policy without state.
        val again = mechanic.transfer(source, destination, 1, permissive)
        assertTrue(again.accepted)
        assertEquals(listOf(6, 2), again.destination.contents)
    }

    @Test
    fun `one mechanic instance serves three consumer policies with independent rules`() {
        val source = Container("s", listOf(1, 2), 2)
        val destination = Container("d", emptyList<Int>(), 1)
        val permissiveOutcome = mechanic.transfer(source, destination, 1, permissive)
        assertEquals(listOf(1), permissiveOutcome.destination.contents)

        val evensOutcome = mechanic.transfer(Container("s", listOf(1, 2), 2), Container("d", emptyList<Int>(), 1), 1, evensOnly)
        assertFalse(evensOutcome.accepted)
        assertEquals("INCOMPATIBLE", evensOutcome.rejectionCode)

        val strictOutcome = mechanic.transfer(Container("s", listOf(2, 4), 2), Container("d", emptyList<Int>(), 1), 2, strict)
        assertFalse(strictOutcome.accepted)
        assertEquals("PARTIAL_NOT_ALLOWED", strictOutcome.rejectionCode)

        // Full and empty destination extremes.
        val full = mechanic.transfer(Container("s", listOf(2), 1), Container("d", listOf(4), 1), 1, permissive)
        assertEquals("DESTINATION_FULL", full.rejectionCode)
        val intoEmpty = mechanic.transfer(Container("s", listOf(2), 1), Container("d", emptyList<Int>(), 0), 1, permissive)
        assertEquals("DESTINATION_FULL", intoEmpty.rejectionCode)
        val fromEmpty = mechanic.transfer(Container("s", emptyList<Int>(), 1), Container("d", emptyList<Int>(), 1), 1, permissive)
        assertEquals("INSUFFICIENT_CONTENT", fromEmpty.rejectionCode)
    }
}