package com.thedirepack.shittygameapp.wfc

import com.thedirepack.shittygameapp.core.ColorId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundedWaveFunctionCollapseTest {

    private fun tile(id: String, color: Int? = null, weight: Double = 1.0): WfcTile =
        WfcTile(id, color?.let(::ColorId), weight)

    private fun adjacency(sourceId: String, direction: WfcDirection, vararg allowed: String): WfcAdjacency =
        WfcAdjacency(sourceId, direction, allowed.toSet())

    private val checkerTiles = listOf(tile("a", 1), tile("b", 2))

    private val checkerAdjacency = listOf(
        adjacency("a", WfcDirection.NORTH, "b"),
        adjacency("a", WfcDirection.EAST, "b"),
        adjacency("a", WfcDirection.SOUTH, "b"),
        adjacency("a", WfcDirection.WEST, "b"),
        adjacency("b", WfcDirection.NORTH, "a"),
        adjacency("b", WfcDirection.EAST, "a"),
        adjacency("b", WfcDirection.SOUTH, "a"),
        adjacency("b", WfcDirection.WEST, "a"),
    )

    private fun checkerConfig(width: Int, height: Int, seed: Long): WfcConfig =
        WfcConfig(width, height, checkerTiles, checkerAdjacency, seed)

    private fun generate(config: WfcConfig, maxSteps: Int = 10_000): WfcResult =
        BoundedWaveFunctionCollapse(maxSteps).generate(config)

    @Test
    fun `small valid pattern collapses to a complete checkerboard`() {
        val result = generate(checkerConfig(4, 4, seed = 7L))

        val success = result as WfcResult.Success
        assertEquals(4, success.grid.width)
        assertEquals(4, success.grid.height)
        assertEquals(16, success.grid.pixels.size)
        assertTrue(success.grid.pixels.all { it != null })
        for (row in 0 until success.grid.height) {
            for (column in 0 until success.grid.width) {
                val here = success.grid.pixels[row * success.grid.width + column]
                if (column + 1 < success.grid.width) {
                    assertTrue(here != success.grid.pixels[row * success.grid.width + column + 1])
                }
                if (row + 1 < success.grid.height) {
                    assertTrue(here != success.grid.pixels[(row + 1) * success.grid.width + column])
                }
            }
        }
    }

    @Test
    fun `same seed produces an identical grid across runs`() {
        val config = checkerConfig(5, 5, seed = 42L)
        val expected = generate(config)
        repeat(5) {
            assertEquals(expected, generate(config))
        }
    }

    @Test
    fun `equal weight tiles with the same seed always pick the same tile`() {
        val config = { seed: Long ->
            WfcConfig(1, 1, listOf(tile("x", 1), tile("y", 2)), emptyList(), seed)
        }
        for (seed in 0L until 30L) {
            assertEquals(generate(config(seed)), generate(config(seed)))
        }
    }

    @Test
    fun `different seeds select different assignments on a one cell grid`() {
        val outcomes = (0L until 60L).map { seed ->
            val result = generate(WfcConfig(1, 1, listOf(tile("x", 1), tile("y", 2)), emptyList(), seed))
            (result as WfcResult.Success).grid.pixels.single()
        }
        assertTrue(ColorId(1) in outcomes)
        assertTrue(ColorId(2) in outcomes)
    }

    @Test
    fun `higher weighted tiles are selected overwhelmingly more often`() {
        var heavyWins = 0
        for (seed in 0L until 100L) {
            val config = WfcConfig(
                1, 1,
                listOf(tile("heavy", 1, weight = 1000.0), tile("light", 2, weight = 1.0)),
                emptyList(),
                seed,
            )
            val result = generate(config) as WfcResult.Success
            if (result.grid.pixels.single() == ColorId(1)) heavyWins++
        }
        assertTrue("expected at least 90 heavy wins, got $heavyWins", heavyWins >= 90)
    }

    @Test
    fun `missing adjacency entry allows every neighbor`() {
        val config = WfcConfig(3, 3, listOf(tile("a", 1), tile("b", 2)), emptyList(), seed = 3L)

        val result = generate(config)

        val success = result as WfcResult.Success
        assertEquals(9, success.grid.pixels.size)
        assertTrue(success.grid.pixels.all { it != null })
    }

    @Test
    fun `empty adjacency entry forbids every neighbor`() {
        val config = WfcConfig(
            1, 2,
            listOf(tile("a", 1)),
            listOf(adjacency("a", WfcDirection.SOUTH)),
            seed = 3L,
        )

        val result = generate(config)

        assertTrue(result is WfcResult.Contradiction)
    }

    @Test
    fun `missing entry is allowed where the equivalent empty entry is not`() {
        val unconstrained = WfcConfig(1, 2, listOf(tile("a", 1)), emptyList(), seed = 3L)
        val forbidden = WfcConfig(
            1, 2,
            listOf(tile("a", 1)),
            listOf(adjacency("a", WfcDirection.SOUTH)),
            seed = 3L,
        )

        assertTrue(generate(unconstrained) is WfcResult.Success)
        assertTrue(generate(forbidden) is WfcResult.Contradiction)
    }

    @Test
    fun `opposite direction entry is enforced when only the neighbor declares it`() {
        // b forbids anything above it; a has no entries at all.
        val config = WfcConfig(
            1, 2,
            listOf(tile("a", 1), tile("b", 2)),
            listOf(adjacency("b", WfcDirection.NORTH)),
            seed = 11L,
        )

        var successes = 0
        for (seed in 0L until 20L) {
            val result = generate(config.copy(seed = seed))
            if (result is WfcResult.Success) {
                successes++
                assertEquals("bottom cell must be a, so it forbids b above it", ColorId(1), result.grid.pixels[1])
            }
        }
        assertTrue(successes > 0)
    }

    @Test
    fun `two sided entries each forbid their own side`() {
        // a only accepts b to the east; b forbids anything to the west.
        // The only consistent filling of a 1x2 row is b followed by a.
        val config = WfcConfig(
            2, 1,
            listOf(tile("a", 1), tile("b", 2)),
            listOf(
                adjacency("a", WfcDirection.EAST, "b"),
                adjacency("b", WfcDirection.WEST),
            ),
            seed = 5L,
        )

        var successes = 0
        for (seed in 0L until 20L) {
            val result = generate(config.copy(seed = seed))
            if (result is WfcResult.Success) {
                successes++
                assertEquals(ColorId(2), result.grid.pixels[0])
                assertEquals(ColorId(1), result.grid.pixels[1])
            }
        }
        assertTrue(successes > 0)
    }

    @Test
    fun `rules that forbid every horizontal neighbor yield a contradiction`() {
        val config = WfcConfig(
            2, 1,
            listOf(tile("a", 1), tile("b", 2)),
            listOf(
                adjacency("a", WfcDirection.EAST),
                adjacency("b", WfcDirection.EAST),
            ),
            seed = 3L,
        )

        assertTrue(generate(config) is WfcResult.Contradiction)
    }

    @Test
    fun `a tile that forbids all four directions cannot fill a grid`() {
        val config = WfcConfig(
            2, 2,
            listOf(tile("a", 1)),
            listOf(
                adjacency("a", WfcDirection.NORTH),
                adjacency("a", WfcDirection.EAST),
                adjacency("a", WfcDirection.SOUTH),
                adjacency("a", WfcDirection.WEST),
            ),
            seed = 3L,
        )

        assertTrue(generate(config) is WfcResult.Contradiction)
    }

    @Test
    fun `an impossible configuration is not reported as success`() {
        val config = WfcConfig(
            3, 1,
            listOf(tile("a", 1)),
            listOf(adjacency("a", WfcDirection.EAST)),
            seed = 9L,
        )

        assertTrue(generate(config) is WfcResult.Contradiction)
    }

    @Test
    fun `work budget exhaustion returns a contradiction instead of looping`() {
        val result = generate(checkerConfig(6, 6, seed = 5L), maxSteps = 2)

        val contradiction = result as WfcResult.Contradiction
        assertTrue(
            "expected the reason to mention the budget, got: ${contradiction.reason}",
            contradiction.reason.contains("budget", ignoreCase = true),
        )
    }

    @Test
    fun `a one cell grid succeeds within a budget of one`() {
        val config = WfcConfig(1, 1, listOf(tile("a", 1)), emptyList(), seed = 1L)

        assertTrue(generate(config, maxSteps = 1) is WfcResult.Success)
    }

    @Test
    fun `a zero budget always returns a contradiction`() {
        val config = WfcConfig(1, 1, listOf(tile("a", 1)), emptyList(), seed = 1L)

        assertTrue(generate(config, maxSteps = 0) is WfcResult.Contradiction)
    }

    @Test
    fun `successful result assigns exactly one tile to every cell`() {
        val result = generate(checkerConfig(5, 7, seed = 13L))

        val success = result as WfcResult.Success
        assertEquals(5, success.grid.width)
        assertEquals(7, success.grid.height)
        assertEquals(35, success.grid.pixels.size)
        assertTrue(success.grid.pixels.all { it == ColorId(1) || it == ColorId(2) })
    }

    @Test
    fun `null colored tiles produce empty pixels`() {
        val config = WfcConfig(2, 2, listOf(tile("empty", null)), emptyList(), seed = 2L)

        val success = generate(config) as WfcResult.Success

        assertTrue(success.grid.pixels.all { it == null })
    }

    @Test
    fun `single colored tile fills every cell with its color`() {
        val config = WfcConfig(3, 2, listOf(tile("solid", 7)), emptyList(), seed = 2L)

        val success = generate(config) as WfcResult.Success

        assertTrue(success.grid.pixels.all { it == ColorId(7) })
    }

    @Test
    fun `no adjacency entries at all yields a full assignment`() {
        val config = WfcConfig(4, 4, listOf(tile("a", 1), tile("b", 2), tile("c", 3)), emptyList(), seed = 77L)

        val success = generate(config) as WfcResult.Success

        assertEquals(16, success.grid.pixels.size)
        assertTrue(success.grid.pixels.all { it != null })
    }

    @Test
    fun `at least one hundred seeds complete deterministically`() {
        val distinctGrids = mutableSetOf<List<ColorId?>>()
        for (seed in 0L until 120L) {
            val first = generate(checkerConfig(6, 6, seed))
            val second = generate(checkerConfig(6, 6, seed))
            assertEquals(first, second)
            val success = first as WfcResult.Success
            assertEquals(36, success.grid.pixels.size)
            distinctGrids += success.grid.pixels
        }
        assertTrue("expected more than one distinct valid assignment, got ${distinctGrids.size}", distinctGrids.size > 1)
    }

    @Test
    fun `success never returns a grid with wrong dimensions`() {
        for (seed in 0L until 20L) {
            val result = generate(checkerConfig(2, 3, seed))
            val success = result as WfcResult.Success
            assertEquals(2, success.grid.width)
            assertEquals(3, success.grid.height)
            assertEquals(6, success.grid.pixels.size)
        }
    }
}
