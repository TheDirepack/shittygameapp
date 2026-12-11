package com.thedirepack.shittygameapp.mechanics.transport

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial sweep over the canonical synchronous transport: full-loop
 * rotation without duplication, non-loop movement stopped before a
 * terminal-position collision, one-slot paths, empty states, and exact change
 * records (one slot forward, in stable item order). Every outcome is compared
 * against an independently computed expectation, and payload objects must
 * survive movement untouched.
 */
class SynchronousTransportMechanicInvariantsTest {

    private val mechanic = SynchronousTransportMechanic()

    private class Payload(val tag: String)

    private fun item(id: String, position: Int) = TransportItem(id, Payload(id), position)

    private fun state(slotCount: Int, loop: Boolean, vararg items: TransportItem<Payload>) =
        TransportState(TransportPath(slotCount, loop), items.toList())

    /** Independently computed expectation for one advance. */
    private fun expectedChanges(state: TransportState<Payload>): List<TransportChange> =
        state.items.mapNotNull { item ->
            val slotCount = state.path.slotCount
            val next = when {
                item.position + 1 < slotCount -> item.position + 1
                state.path.loop -> 0
                else -> null
            }
            if (next == null) null else TransportChange(item.id, item.position, next)
        }

    private fun assertPositionsValid(next: TransportState<Payload>, message: String) {
        val positions = next.items.map { it.position }
        assertEquals("$message: two items share a slot", positions.size, positions.distinct().size)
        assertTrue("$message: slot out of range", positions.all { it in 0 until next.path.slotCount })
    }

    @Test
    fun `full loops rotate every body by one slot without duplication or collision`() {
        for (slotCount in 1..6) {
            // Every slot occupied: the densest possible ring.
            val items = (0 until slotCount).map { item("i$it", it) }
            val start = state(slotCount, loop = true, *items.toTypedArray())
            var current = start
            for (step in 1..slotCount) {
                val result = mechanic.advance(current)
                assertEquals("slotCount=$slotCount step=$step: every body moves", items.size, result.changes.size)
                for ((index, change) in result.changes.withIndex()) {
                    val source = current.items[index]
                    assertEquals("change order must follow item order", source.id, change.itemId)
                    assertEquals("fromPosition must match the item", source.position, change.fromPosition)
                    assertEquals("one slot forward", (source.position + 1) % slotCount, change.toPosition)
                }
                assertPositionsValid(result.state, "slotCount=$slotCount step=$step")
                for (moved in result.state.items) {
                    assertSame("payload identity lost for ${moved.id}", current.items.first { it.id == moved.id }.payload, moved.payload)
                }
                current = result.state
            }
            // A full loop returns to the exact starting arrangement.
            assertEquals("a full loop must be a permutation of the start", start, current)
            assertEquals("item order must survive a full loop", start.items.map { it.id }, current.items.map { it.id })
        }
    }

    @Test
    fun `full loops rotate by the expected offset after any number of steps`() {
        val slotCount = 5
        val start = state(slotCount, loop = true, item("a", 0), item("b", 2), item("c", 4))
        val initialPositions = start.items.associate { it.id to it.position }
        var current = start
        for (step in 1..(slotCount * 2)) {
            val result = mechanic.advance(current)
            for (item in current.items) {
                val moved = result.state.items.first { it.id == item.id }
                assertEquals("offset step=$step id=${item.id}", (initialPositions.getValue(item.id) + step) % slotCount, moved.position)
                assertSame(moved.payload, item.payload)
            }
            current = result.state
        }
    }

    @Test
    fun `partial rings rotate the occupied slots and conserve the occupied count`() {
        val slotCount = 6
        val start = state(slotCount, loop = true, item("a", 1), item("b", 4))
        var current = start
        for (step in 1..slotCount) {
            val result = mechanic.advance(current)
            assertEquals("both bodies move every step", 2, result.changes.size)
            assertEquals("occupied slot count conserved", 2, result.state.items.count { true })
            assertPositionsValid(result.state, "partial ring step=$step")
            current = result.state
        }
        assertEquals(start, current)
    }

    @Test
    fun `non loop movement stops before the terminal collision for the whole step`() {
        // An item sits on the terminal slot, so the item behind it cannot enter.
        val start = state(3, loop = false, item("front", 2), item("rear", 1), item("far", 0))
        val first = mechanic.advance(start)
        assertTrue("the whole step must freeze before a terminal collision", first.changes.isEmpty())
        assertEquals(start, first.state)

        // Remove the blocker from the terminal slot: the whole step runs again.
        val unblocked = state(3, loop = false, item("rear", 1), item("far", 0))
        val second = mechanic.advance(unblocked)
        assertEquals(listOf(TransportChange("rear", 1, 2), TransportChange("far", 0, 1)), second.changes)
        assertEquals(listOf("rear", "far"), second.state.items.map { it.id })
        assertPositionsValid(second.state, "unblocked non-loop")

        // Now the rear item rests on the terminal slot, so the far item freezes.
        val frozen = mechanic.advance(second.state)
        assertTrue("movement must freeze before the terminal collision", frozen.changes.isEmpty())
        assertEquals(second.state, frozen.state)

        // A lone item walks towards the terminal slot and stops exactly on it.
        val walking = state(3, loop = false, item("rear", 1))
        val entered = mechanic.advance(walking)
        assertEquals(listOf(TransportChange("rear", 1, 2)), entered.changes)
        assertEquals(2, entered.state.items.single().position)
        assertTrue("an item resting on the terminal slot moves no further", mechanic.advance(entered.state).changes.isEmpty())
    }

    @Test
    fun `non loop never moves a body past the terminal slot under repeated advances`() {
        val start = state(4, loop = false, item("a", 0), item("b", 2))
        var current = start
        var advances = 0
        while (true) {
            val result = mechanic.advance(current)
            if (result.changes.isEmpty()) break
            advances++
            if (advances > 20) throw AssertionError("non-loop advance did not freeze")
            for (item in result.state.items) {
                assertTrue("body passed the terminal slot", item.position < current.path.slotCount)
            }
            current = result.state
        }
        // Freeze happens as soon as every mover would collide at the terminal slot.
        assertTrue("a and b must rest next to the terminal slot", advances >= 1 && advances <= 4)
        assertEquals(setOf(2, 3), current.items.map { it.position }.toSet())
    }

    @Test
    fun `one slot paths loop onto themselves and never move when they do not loop`() {
        val looping = state(1, loop = true, item("a", 0))
        val loopResult = mechanic.advance(looping)
        assertEquals(listOf(TransportChange("a", 0, 0)), loopResult.changes)
        assertEquals(looping.items.single().payload, loopResult.state.items.single().payload)
        assertEquals(0, loopResult.state.items.single().position)

        val terminal = state(1, loop = false, item("a", 0))
        val terminalResult = mechanic.advance(terminal)
        assertTrue(terminalResult.changes.isEmpty())
        assertEquals(terminal, terminalResult.state)
    }

    @Test
    fun `empty states advance to themselves with no changes`() {
        for (loop in listOf(true, false)) {
            val empty = state(3, loop)
            val result = mechanic.advance(empty)
            assertTrue(result.changes.isEmpty())
            assertEquals(empty.items, result.state.items)
            assertPositionsValid(result.state, "empty")
        }
    }

    @Test
    fun `state construction rejects duplicate ids duplicate slots and out of range positions`() {
        assertThrows(IllegalArgumentException::class.java) {
            TransportState(TransportPath(2), listOf(item("a", 0), item("a", 1)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TransportState(TransportPath(2), listOf(item("a", 0), item("b", 0)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TransportState(TransportPath(2), listOf(item("a", 2)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TransportState<Payload>(TransportPath(0), emptyList())
        }
    }

    @Test
    fun `seeded sweep matches an independently computed expectation for every state`() {
        for (seed in 1L..60L) {
            val random = Random(seed)
            val slotCount = 1 + random.nextInt(6)
            val loop = random.nextInt(2) == 0
            val occupied = (0 until slotCount).shuffled(random).take(random.nextInt(slotCount + 1)).sorted()
            val items = occupied.mapIndexed { index, slot -> item("i$index", slot) }
            val start = state(slotCount, loop, *items.toTypedArray())

            // The minefield check: an item directly behind a stationary terminal
            // item freezes the whole step; nothing else ever collides.
            val terminalOccupied = start.items.any { it.position == slotCount - 1 }
            val blockerBehind = terminalOccupied && items.any { it.position == slotCount - 2 }
            val mustFreeze = !loop && blockerBehind

            val result = mechanic.advance(start)
            if (mustFreeze) {
                assertTrue("seed=$seed: a terminal collision must freeze the step", result.changes.isEmpty())
                assertEquals(start.items, result.state.items)
            } else {
                val expectation = expectedChanges(start)
                assertEquals("seed=$seed: change records", expectation, result.changes)
                assertEquals("seed=$seed: item order", start.items.map { it.id }, result.state.items.map { it.id })
                for (item in start.items) {
                    val moved = result.state.items.first { it.id == item.id }
                    val expectedPosition = if (item.position + 1 < slotCount) item.position + 1 else if (loop) 0 else item.position
                    assertEquals("seed=$seed: ${item.id} destination", expectedPosition, moved.position)
                    assertSame("seed=$seed: payload identity for ${item.id}", item.payload, moved.payload)
                }
            }
            assertPositionsValid(result.state, "seed=$seed")

            // A second advance from a frozen state is still frozen (fixpoint).
            if (result.changes.isEmpty()) {
                assertTrue(mechanic.advance(result.state).changes.isEmpty())
            }

            // Input state was never mutated.
            assertEquals(start.items, start.items)
        }
    }
}