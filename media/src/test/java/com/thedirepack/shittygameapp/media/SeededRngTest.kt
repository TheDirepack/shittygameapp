package com.thedirepack.shittygameapp.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeededRngTest {
    @Test
    fun `same seed produces identical sequences`() {
        val first = SeededRng(12345L)
        val second = SeededRng(12345L)
        repeat(100) {
            assertEquals(first.nextLong(), second.nextLong())
        }
    }

    @Test
    fun `negative seeds are equally stable`() {
        val first = SeededRng(-1L)
        val second = SeededRng(-1L)
        repeat(50) {
            assertEquals(first.nextLong(), second.nextLong())
        }
    }

    @Test
    fun `different seeds diverge`() {
        val values = (0L..20L).map { SeededRng(it).nextLong() }
        assertEquals(values.size, values.toSet().size)
    }

    @Test
    fun `bounded draws stay within bounds`() {
        val rng = SeededRng(7L)
        for (bound in listOf(1L, 2L, 3L, 97L, 195075L, Long.MAX_VALUE)) {
            repeat(200) {
                val value = rng.nextLong(bound)
                assertTrue("value $value outside 0 until $bound", value in 0 until bound)
            }
        }
    }

    @Test
    fun `bounded draws are deterministic`() {
        val first = SeededRng(9L)
        val second = SeededRng(9L)
        repeat(100) {
            assertEquals(first.nextLong(1000L), second.nextLong(1000L))
        }
    }

    @Test
    fun `bound of one always yields zero`() {
        val rng = SeededRng(3L)
        repeat(50) {
            assertEquals(0L, rng.nextLong(1L))
        }
    }

    @Test
    fun `non-positive bound is rejected`() {
        val rng = SeededRng(1L)
        for (bound in listOf(0L, -5L)) {
            try {
                rng.nextLong(bound)
                throw AssertionError("bound=$bound must be rejected")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test
    fun `integer helper matches long helper bounds`() {
        val rng = SeededRng(11L)
        repeat(100) {
            val value = rng.nextInt(50)
            assertTrue(value in 0 until 50)
        }
    }
}
