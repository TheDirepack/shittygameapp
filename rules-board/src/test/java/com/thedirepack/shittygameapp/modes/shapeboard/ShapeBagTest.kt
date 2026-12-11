package com.thedirepack.shittygameapp.modes.shapeboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeBagTest {

    @Test
    fun `shapeAt is a pure function of bag seed and draw index`() {
        val bagSeed = ShapeBag.bagSeedFor(7L, 3)
        for (index in 0 until 64) {
            assertEquals(ShapeBag.shapeAt(bagSeed, index), ShapeBag.shapeAt(bagSeed, index))
        }
    }

    @Test
    fun `bagSeedFor is deterministic and distinct per level index`() {
        assertEquals(ShapeBag.bagSeedFor(123L, 5), ShapeBag.bagSeedFor(123L, 5))
        val seeds = (0 until 128).map { ShapeBag.bagSeedFor(99L, it) }
        assertEquals("level indices must derive distinct bag seeds", 128, seeds.distinct().size)
        assertNotEquals(ShapeBag.bagSeedFor(1L, 0), ShapeBag.bagSeedFor(2L, 0))
    }

    @Test
    fun `draws stay inside the catalog and vary over a long horizon`() {
        val bagSeed = ShapeBag.bagSeedFor(4242L, 0)
        val drawn = (0 until 256).map { ShapeBag.shapeAt(bagSeed, it) }.toSet()
        assertTrue(drawn.isNotEmpty())
        assertTrue(drawn.all { it in ShapeCatalog.all })
        assertTrue("256 draws should reach most of the catalog", drawn.size >= ShapeCatalog.all.size / 2)
    }

    @Test
    fun `negative draw indices are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { ShapeBag.shapeAt(1L, -1) }
        assertThrows(IllegalArgumentException::class.java) { ShapeBag.refill(1L, -1) }
        assertThrows(IllegalArgumentException::class.java) { ShapeBag.bagSeedFor(1L, -1) }
    }

    @Test
    fun `refill returns the next hand in draw order and advances the cursor`() {
        val bagSeed = ShapeBag.bagSeedFor(11L, 2)
        val refill = ShapeBag.refill(bagSeed, firstIndex = 6)

        assertEquals(ShapeBag.HAND_SIZE, refill.offers.size)
        assertEquals((0 until ShapeBag.HAND_SIZE).map { ShapeBag.shapeAt(bagSeed, 6 + it) }, refill.offers.map { it.shapeId })
        assertEquals(listOf("r6", "r7", "r8"), refill.offers.map { it.id })
        assertEquals(9, refill.nextBagIndex)
    }

    @Test
    fun `consecutive refills never repeat offer ids`() {
        val bagSeed = ShapeBag.bagSeedFor(11L, 2)
        val first = ShapeBag.refill(bagSeed, 0)
        val second = ShapeBag.refill(bagSeed, first.nextBagIndex)
        val third = ShapeBag.refill(bagSeed, second.nextBagIndex)

        val ids = first.offers + second.offers + third.offers
        assertEquals(3 * ShapeBag.HAND_SIZE, ids.map { it.id }.distinct().size)
        assertTrue(ids.all { it.id.startsWith("r") })
    }
}
