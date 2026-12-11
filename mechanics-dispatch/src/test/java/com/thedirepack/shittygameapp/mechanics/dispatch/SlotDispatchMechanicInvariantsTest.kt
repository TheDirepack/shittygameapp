package com.thedirepack.shittygameapp.mechanics.dispatch

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial sweep over the canonical slot dispatch: first-free-slot
 * assignment, duplicate-job rejection, full-slot rejection, exactly-once
 * release, boundary slot indices, and list-copy isolation so a caller can
 * never mutate engine state through a returned snapshot.
 */
class SlotDispatchMechanicInvariantsTest {

    private val mechanic = SlotDispatchMechanic()

    private class Payload(val tag: String)

    private fun job(id: String, tag: String = id) = DispatchJob(id, Payload(tag))

    private fun slotsOf(vararg jobs: DispatchJob<Payload>?): DispatchSlots<Payload> =
        DispatchSlots(jobs.toList(), jobs.size)

    @Test
    fun `dispatch fills the first free slot and preserves every other job object`() {
        val state = slotsOf(null, job("b"), null, job("d"))
        val result = mechanic.dispatch(state, job("new"))
        assertTrue(result.accepted)
        assertEquals(0, result.slotIndex)
        assertEquals(listOf("new", "b", null, "d"), result.state.jobs.map { it?.id })
        assertSame("untouched job was rebuilt", state.jobs[1], result.state.jobs[1])
        assertSame("untouched job was rebuilt", state.jobs[3], result.state.jobs[3])
        assertSame("payload must be the caller's object", result.state.jobs[0]?.payload, result.state.jobs[0]?.payload)
    }

    @Test
    fun `release is exactly once and free slots accept the same id again`() {
        val first = mechanic.dispatch(slotsOf(null, null), job("a", "first"))
        assertTrue(first.accepted)
        assertEquals(0, first.slotIndex)
        val released = mechanic.release(first.state, 0)
        assertTrue(released.accepted)
        assertEquals(0, released.slotIndex)
        assertFalse("job survived its release", released.state.jobs.any { it != null })

        val again = mechanic.release(released.state, 0)
        assertFalse(again.accepted)
        assertEquals("EMPTY_SLOT", again.rejectionCode)
        assertSame(released.state, again.state)

        // Same id may be dispatched again after the release.
        val redispatched = mechanic.dispatch(released.state, DispatchJob("a", Payload("second")))
        assertTrue(redispatched.accepted)
        assertEquals(0, redispatched.slotIndex)
        assertSame("the new payload must be the fresh object", "second", (redispatched.state.jobs[0]?.payload as Payload).tag)
    }

    @Test
    fun `duplicate jobs are rejected by id wherever they sit and never mutate the state`() {
        val state = slotsOf(job("a", "one"), job("b", "two"), null)
        for (slot in 0 until 2) {
            val duplicate = mechanic.dispatch(state, DispatchJob(state.jobs[slot]!!.id, Payload("copy")))
            assertFalse(duplicate.accepted)
            assertEquals("DUPLICATE_JOB", duplicate.rejectionCode)
            assertSame("rejected dispatch must return the input state", state, duplicate.state)
        }
        // A duplicate is rejected even when a free slot exists and even when full.
        val full = mechanic.dispatch(slotsOf(job("a"), job("b")), DispatchJob("a", Payload("copy")))
        assertFalse(full.accepted)
        assertEquals("DUPLICATE_JOB", full.rejectionCode)
    }

    @Test
    fun `full slots reject any dispatch and the empty board fills from slot zero`() {
        val full = slotsOf(job("a"), job("b"), job("c"))
        val rejected = mechanic.dispatch(full, job("d"))
        assertFalse(rejected.accepted)
        assertEquals("SLOTS_FULL", rejected.rejectionCode)
        assertSame(full, rejected.state)

        val empty: DispatchSlots<Payload> = DispatchSlots(List(3) { null }, 3)
        val first = mechanic.dispatch(empty, job("a"))
        assertEquals(0, first.slotIndex)
        val second = mechanic.dispatch(first.state, job("b"))
        assertEquals(1, second.slotIndex)
        val third = mechanic.dispatch(second.state, job("c"))
        assertEquals(2, third.slotIndex)
        val fourth = mechanic.dispatch(third.state, job("d"))
        assertFalse(fourth.accepted)
        assertEquals("SLOTS_FULL", fourth.rejectionCode)
    }

    @Test
    fun `release validates the slot index against the capacity at both ends`() {
        val state = slotsOf(job("a"), null)
        assertEquals("INVALID_SLOT", mechanic.release(state, 2).rejectionCode)
        assertEquals("INVALID_SLOT", mechanic.release(state, -1).rejectionCode)
        assertEquals("EMPTY_SLOT", mechanic.release(state, 1).rejectionCode)
        assertTrue(mechanic.release(state, 0).accepted)
        assertSame(state, mechanic.release(state, 1).state)
        assertSame(state, mechanic.release(state, -1).state)
    }

    @Test
    fun `single slot dispatch and release boundaries`() {
        val state: DispatchSlots<Payload> = DispatchSlots(listOf(null), 1)
        val dispatched = mechanic.dispatch(state, job("only"))
        assertTrue(dispatched.accepted)
        assertEquals(0, dispatched.slotIndex)
        val overfilled = mechanic.dispatch(dispatched.state, job("other"))
        assertEquals("SLOTS_FULL", overfilled.rejectionCode)
        val released = mechanic.release(dispatched.state, 0)
        assertTrue(released.accepted)
        assertTrue(released.state.jobs.single() == null)
        assertEquals("EMPTY_SLOT", mechanic.release(released.state, 0).rejectionCode)
    }

    @Test
    fun `returned job lists are copies the caller cannot write through`() {
        val state = slotsOf(null, job("b"), null)
        val dispatched = mechanic.dispatch(state, job("a"))
        assertNotSame(state.jobs, dispatched.state.jobs)
        assertNotSame(state, dispatched.state)
        // The input state is untouched by the accepted dispatch.
        assertEquals(listOf(null, "b", null), state.jobs.map { it?.id })
        assertEquals(listOf("a", "b", null), dispatched.state.jobs.map { it?.id })
    }

    @Test
    fun `seeded dispatch release sweep keeps every invariant`() {
        for (seed in 1L..25L) {
            val random = Random(seed)
            val capacity = 1 + random.nextInt(5)
            var state = DispatchSlots<Payload>(List(capacity) { null }, capacity)
            val live = mutableSetOf<String>()
            var nextId = 0

            fun freshId(): String = "j${nextId++}"

            for (operation in 0 until 60) {
                val snapshot = state
                if (random.nextInt(2) == 0) {
                    val id = if (live.isNotEmpty() && random.nextInt(3) == 0) live.random(random) else freshId()
                    val result = mechanic.dispatch(state, DispatchJob(id, Payload(id)))
                    if (live.contains(id)) {
                        assertFalse("duplicate accepted seed=$seed", result.accepted)
                        assertEquals("DUPLICATE_JOB", result.rejectionCode)
                        assertSame(snapshot, result.state)
                    } else if (live.size == capacity) {
                        assertFalse("dispatch into full slots accepted seed=$seed", result.accepted)
                        assertEquals("SLOTS_FULL", result.rejectionCode)
                        assertSame(snapshot, result.state)
                    } else {
                        assertTrue("dispatch rejected seed=$seed: ${result.rejectionCode}", result.accepted)
                        live += id
                        // First free slot, and nothing else moved.
                        assertEquals("first free slot seed=$seed", snapshot.jobs.indexOfFirst { it == null }, result.slotIndex)
                        // Every previously occupied slot still holds the very same job object, and
                        // exactly the first free slot changed from empty to occupied.
                        snapshot.jobs.forEachIndexed { index, previous ->
                            if (previous == null) {
                                assertTrue(
                                    "only slot ${result.slotIndex} may become occupied seed=$seed",
                                    result.state.jobs[index] == null || index == result.slotIndex,
                                )
                            } else {
                                assertSame("survivor job must be the same object seed=$seed slot=$index", previous, result.state.jobs[index])
                            }
                        }
                        assertEquals(capacity, result.state.jobs.size)
                        state = result.state
                    }
                } else {
                    val slot = random.nextInt(capacity + 2) - 1 // includes -1 and capacity
                    val result = mechanic.release(state, slot)
                    if (slot !in 0 until capacity) {
                        assertFalse("out-of-range release accepted seed=$seed slot=$slot", result.accepted)
                        assertEquals("INVALID_SLOT", result.rejectionCode)
                        assertSame(snapshot, result.state)
                    } else if (snapshot.jobs[slot] == null) {
                        assertFalse("release of an empty slot accepted seed=$seed", result.accepted)
                        assertEquals("EMPTY_SLOT", result.rejectionCode)
                        assertSame(snapshot, result.state)
                    } else {
                        assertTrue("release rejected seed=$seed: ${result.rejectionCode}", result.accepted)
                        live -= snapshot.jobs[slot]!!.id
                        assertTrue(result.state.jobs[slot] == null)
                        state = result.state
                    }
                }
                // Structural invariant: unique live ids, capacity-sized list.
                assertEquals(capacity, state.jobs.size)
                val ids = state.jobs.filterNotNull().map { it.id }
                assertEquals("duplicate live id seed=$seed", ids.size, ids.distinct().size)
                assertEquals("live set drift seed=$seed", live, ids.toSet())
            }
        }
    }
}