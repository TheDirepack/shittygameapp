package com.thedirepack.shittygameapp.modes.mergedrop

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.mechanics.grid.GridBoard
import com.thedirepack.shittygameapp.mechanics.grid.GridItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Board obstacle rules: static cells never hold a tile, never accept a slide, and are
 * never spawn targets. The generator only commits an obstacle set that leaves at least
 * one legal slide, so no level is born terminal.
 */
class MergeDropObstacleTest {

    private val generator = MergeDropGenerator()
    private val size = MergeDropState.BOARD_SIZE

    private fun obstacles(vararg cells: Pair<Int, Int>): Set<GridPosition> =
        cells.map { GridPosition(it.first, it.second) }.toSet()

    private fun boardWith(vararg cells: Pair<Int, Int>): GridBoard<Int> =
        GridBoard(size, size, obstacles = obstacles(*cells))

    private fun boardWith(items: List<GridItem<Int>>, vararg cells: Pair<Int, Int>): GridBoard<Int> =
        GridBoard(size, size, items = items, obstacles = obstacles(*cells))

    private fun tile(id: Long, row: Int, column: Int, value: Int): GridItem<Int> =
        GridItem(MergeDropState.tileId(id), setOf(GridPosition(row, column)), value)

    @Test
    fun `spawn policy never targets an obstacle cell`() {
        val board = boardWith(0 to 0, 1 to 1, 2 to 2, 3 to 3)
        val empties = MergeDropSpawnPolicy.emptyPositions(board)
        assertTrue("obstacles are excluded from spawn cells", empties.none { it in board.obstacles })
        assertEquals(size * size - board.obstacles.size, empties.size)

        var nextId = 1L
        var current = board
        repeat(6) {
            val spawn = MergeDropSpawnPolicy.spawn(current, 1234567L + it, nextId) ?: return@repeat
            current = spawn.board
            nextId = spawn.nextItemId
            val cell = spawn.item.cells.single()
            assertFalse("spawned tile landed on an obstacle: $cell", cell in board.obstacles)
        }
    }

    @Test
    fun `a tile never slides into an obstacle cell`() {
        // Column 1 holds an obstacle at row 2; tiles above rest on top of it and tiles
        // below cannot rise through it. Values differ so no merge hides a tile.
        val blocked = boardWith(
            items = listOf(tile(1, 0, 1, 2), tile(2, 3, 1, 4)),
            cells = arrayOf(2 to 1),
        )
        val policy = MergeDropSlidePolicy()
        for (direction in DropDirection.entries) {
            val outcome = policy.apply(blocked, direction, 10L)
            for (item in outcome.board.items) {
                assertFalse(
                    "$direction moved a tile onto an obstacle",
                    item.cells.any { it in blocked.obstacles },
                )
            }
            assertEquals(
                "$direction preserved the tile count",
                blocked.items.size,
                outcome.board.items.size,
            )
        }
        val down = policy.apply(blocked, DropDirection.DOWN, 10L)
        val topCell = down.board.items.single { it.value == 2 }.cells.single()
        assertEquals("the falling tile rests on the obstacle", GridPosition(1, 1), topCell)
    }

    @Test
    fun `an obstacle blocks the slide that would pass through it`() {
        val policy = MergeDropSlidePolicy()
        // Obstacle directly above the tile: both vertical slides are no-ops.
        val walled = boardWith(items = listOf(tile(1, 3, 1, 2)), cells = arrayOf(2 to 1))
        assertFalse("UP through an obstacle changes nothing", policy.apply(walled, DropDirection.UP, 1L).changed)
        assertFalse("DOWN at the floor changes nothing", policy.apply(walled, DropDirection.DOWN, 1L).changed)

        // Obstacle one row further up: the slide is legal but stops under the obstacle.
        val limited = boardWith(items = listOf(tile(1, 3, 1, 2)), cells = arrayOf(1 to 1))
        val up = policy.apply(limited, DropDirection.UP, 1L)
        assertTrue("UP is legal with room above the tile", up.changed)
        assertEquals(
            "the tile stops directly under the obstacle",
            GridPosition(2, 1),
            up.board.items.single().cells.single(),
        )
    }

    @Test
    fun `early generated levels carry no obstacles`() {
        for (levelIndex in 0 until MergeDropGenerator.OBSTACLE_START) {
            for (seed in listOf(0L, 7L, -3L)) {
                val board = generator.generate(seed, levelIndex).initialState.board
                assertEquals("level $levelIndex seed $seed", emptySet<GridPosition>(), board.obstacles)
            }
        }
    }

    @Test
    fun `later generated levels add bounded obstacles and stay playable`() {
        for (levelIndex in listOf(
            MergeDropGenerator.OBSTACLE_START,
            MergeDropGenerator.OBSTACLE_START + MergeDropGenerator.OBSTACLE_STEP,
            MergeDropGenerator.OBSTACLE_START + 4 * MergeDropGenerator.OBSTACLE_STEP,
            40,
        )) {
            for (seed in 0L until 25L) {
                val level = generator.generate(seed, levelIndex)
                val board = level.initialState.board
                assertTrue(
                    "level $levelIndex seed $seed has obstacles",
                    board.obstacles.isNotEmpty(),
                )
                assertTrue(
                    "obstacles stay bounded",
                    board.obstacles.size <= MergeDropGenerator.MAX_OBSTACLES,
                )
                assertTrue(
                    "no tile starts on an obstacle",
                    board.items.none { item -> item.cells.any { it in board.obstacles } },
                )
                assertTrue(
                    "a legal slide survives the obstacles",
                    level.witness.isNotEmpty(),
                )
                assertTrue("level is running", level.initialState.outcome == Outcome.RUNNING)
            }
        }
    }

    @Test
    fun `obstacle levels are deterministic and differ from obstacle-free ones`() {
        val a = generator.generate(9L, MergeDropGenerator.OBSTACLE_START).initialState.board
        val b = generator.generate(9L, MergeDropGenerator.OBSTACLE_START).initialState.board
        assertEquals(a, b)
        val plain = generator.generate(9L, 0).initialState.board
        assertNotEquals(plain, a)
    }

    @Test
    fun `an obstacle board can still be lost when nothing moves`() {
        // A checkerboard of four distinct values: no two orthogonally adjacent tiles are
        // equal, so nothing can merge, and every non-obstacle cell holds a tile.
        val ladder = listOf(2, 4, 8, 16)
        val items = ArrayList<GridItem<Int>>()
        var nextId = 1L
        for (row in 0 until size) {
            for (column in 0 until size) {
                if (row == size - 1 && column == size - 1) continue
                items += tile(nextId++, row, column, ladder[(row + column) % ladder.size])
            }
        }
        val board = boardWith(items, size - 1 to size - 1)
        assertEquals(size * size, board.items.size + board.obstacles.size)
        val policy = MergeDropSlidePolicy()
        assertFalse("a walled full board has no legal move", policy.hasLegalMove(board, 99L))
    }
}