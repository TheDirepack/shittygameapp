package com.thedirepack.shittygameapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AntArtMultiLaneTest {

    @Test
    fun `front source of any lane is accessible while buried sources are rejected`() {
        val grid = PixelGrid(
            width = 2,
            height = 2,
            pixels = listOf(ColorId(1), ColorId(2), ColorId(1), ColorId(2)),
        )
        val sources = listOf(
            SourceContainer("l0-0", ColorId(1), 1, lane = 0),
            SourceContainer("l1-0", ColorId(2), 1, lane = 1),
            SourceContainer("l0-1", ColorId(1), 1, lane = 0),
            SourceContainer("l1-1", ColorId(2), 1, lane = 1),
        )
        val spec = LevelSpec(
            seed = 1L,
            levelIndex = 0,
            generatorId = "test",
            generatorVersion = 1,
            fullArt = grid,
            initialState = GameState(grid, sources, emptyList(), maxActiveSlots = 4),
            witness = emptyList(),
        )
        val game = AntArtGame(spec)

        // Buried source in lane 1 is rejected without mutation.
        val buried = game.dispatch("l1-1")
        assertFalse(buried.accepted)
        assertEquals(RejectionReason.SOURCE_INACCESSIBLE, buried.rejectionReason)
        assertEquals(4, game.state.queuedSources.size)

        // Front source of lane 1 can be dispatched before lane 0.
        val lane1Front = game.dispatch("l1-0")
        assertTrue(lane1Front.accepted)
        assertEquals(listOf("l0-0", "l0-1", "l1-1"), game.state.queuedSources.map { it.id })

        // Now l1-1 is the front of lane 1 and becomes accessible.
        val lane1Next = game.dispatch("l1-1")
        assertTrue(lane1Next.accepted)
        assertEquals(listOf("l0-0", "l0-1"), game.state.queuedSources.map { it.id })
    }
}
