package com.thedirepack.shittygameapp.mechanics.dispatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SlotDispatchMechanicTest {
    private val mechanic = SlotDispatchMechanic()

    @Test
    fun `dispatch uses first free slot and release frees it exactly once`() {
        val initial = DispatchSlots<String>(listOf(null, DispatchJob("existing", "x"), null), 3)
        val result = mechanic.dispatch(initial, DispatchJob("new", "y"))
        assertTrue(result.accepted)
        assertEquals(0, result.slotIndex)
        assertEquals(listOf("new", "existing", null), result.state.jobs.map { it?.id })
        val released = mechanic.release(result.state, 0)
        assertTrue(released.accepted)
        assertEquals(listOf(null, DispatchJob("existing", "x"), null), released.state.jobs)
        assertEquals("EMPTY_SLOT", mechanic.release(released.state, 0).rejectionCode)
    }

    @Test
    fun `full slots and duplicate ids reject without mutation`() {
        val initial = DispatchSlots(listOf(DispatchJob("a", "a"), DispatchJob("b", "b")), 2)
        assertEquals("SLOTS_FULL", mechanic.dispatch(initial, DispatchJob("c", "c")).rejectionCode)
        val duplicate = mechanic.dispatch(initial, DispatchJob("a", "copy"))
        assertFalse(duplicate.accepted)
        assertEquals("DUPLICATE_JOB", duplicate.rejectionCode)
        assertSame(initial, duplicate.state)
    }

    @Test
    fun `release validation is stable`() {
        val initial = DispatchSlots<String>(listOf(null, null), 2)
        assertEquals("INVALID_SLOT", mechanic.release(initial, 2).rejectionCode)
        assertEquals("EMPTY_SLOT", mechanic.release(initial, 0).rejectionCode)
        assertSame(initial, mechanic.release(initial, 0).state)
    }
}
