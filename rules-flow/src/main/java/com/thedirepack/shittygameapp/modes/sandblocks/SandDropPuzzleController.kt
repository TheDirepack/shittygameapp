package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.Outcome

/** Optional axis restriction on a sliding sand tray (matches Play Store ↔ / ↕ sliders). */
enum class TrayAxisLock {
    FREE,
    HORIZONTAL,
    VERTICAL,
}

/**
 * A fine-grained sand tank embedded in the board coordinate space.
 *
 * Occupies grid cells `[gridCol .. gridCol + gridColsSpan)` × `[gridRow .. gridRow + gridRowsSpan)`.
 * Grains are stored in a flat [IntArray] (`0 = empty`, `1..N = ColorId.value`) for zero-GC 60fps simulation.
 */
data class SandTank(
    val id: String,
    val gridCol: Int,
    val gridRow: Int,
    val gridColsSpan: Int,
    val gridRowsSpan: Int,
    val grainWidth: Int,
    val grainHeight: Int,
    val grains: IntArray,
) {
    fun countColor(colorValue: Int): Int {
        var n = 0
        for (g in grains) if (g == colorValue) n++
        return n
    }

    fun remainingGrains(): Int {
        var n = 0
        for (g in grains) if (g != 0) n++
        return n
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SandTank) return false
        return id == other.id &&
            gridCol == other.gridCol &&
            gridRow == other.gridRow &&
            gridColsSpan == other.gridColsSpan &&
            gridRowsSpan == other.gridRowsSpan &&
            grainWidth == other.grainWidth &&
            grainHeight == other.grainHeight &&
            grains.contentEquals(other.grains)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + gridCol
        result = 31 * result + gridRow
        result = 31 * result + grains.contentHashCode()
        return result
    }
}

/** A hollow colored tray/box on the 2D sliding grid. */
data class SandTray(
    val id: String,
    val color: ColorId,
    val col: Int,
    val row: Int,
    val widthCells: Int,
    val heightCells: Int,
    val capacity: Int,
    val filled: Int = 0,
    val axisLock: TrayAxisLock = TrayAxisLock.FREE,
    val pouringNow: Boolean = false,
    val freezeRemaining: Int = 0,
) {
    val isFull: Boolean get() = filled >= capacity
    val isFrozen: Boolean get() = freezeRemaining > 0
    val fillFraction: Float get() = if (capacity <= 0) 1f else (filled.toFloat() / capacity).coerceIn(0f, 1f)
    val area: Int get() = widthCells * heightCells

    fun occupies(c: Int, r: Int): Boolean =
        c in col until (col + widthCells) && r in row until (row + heightCells)
}

/**
 * Immutable snapshot of a multi-tank, variable-grid Rollic-style **Sand Blocks: Drop Puzzle** level.
 *
 * The board is a unified `boardCols × boardRows` grid: [tanks] occupy fixed rectangular regions
 * (typically at the top or sides), and [trays] slide freely across all remaining cells without
 * overlapping tanks, walls, or other trays.
 */
data class SandDropPuzzleState(
    val levelIndex: Int,
    val boardCols: Int,
    val boardRows: Int,
    val tanks: List<SandTank>,
    val trays: List<SandTray>,
    val activeTrayId: String?,
    val remainingTicks: Int,
    val maxTicks: Int,
    val stepCount: Int = 0,
    val outcome: Outcome = Outcome.RUNNING,
) {
    val remainingGrains: Int get() = tanks.sumOf { it.remainingGrains() }
    val clearedTrays: Int get() = trays.count { it.isFull }
    val secondsLeft: Int get() = ((remainingTicks + 59) / 60).coerceAtLeast(0)
}

/**
 * High-performance Rollic-style "Sand Blocks: Drop Puzzle" controller.
 *
 * Improvements:
 * - Zero-allocation [IntArray] cellular-automata sand simulation with fluid angle-of-repose
 *   (straight down, ±1 diagonal, ±2 shallow slide) and generous funnel pull near active trays.
 * - Multi-tank, variable-grid-size levels (`6×7` through `8×8`) with varied tray sizes
 *   (`1×1`, `1×2`, `2×1`, `2×2`, `3×1`) and area-proportional capacities.
 * - Strict 2D collision against tanks and other active trays, plus smooth single-step sliding.
 */
class SandDropPuzzleController(
    seed: Long,
    levelIndex: Int = 0,
) {
    private var currentState: SandDropPuzzleState = generateLevel(seed, levelIndex)
    val state: SandDropPuzzleState get() = currentState

    fun selectTray(trayId: String?) {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return
        if (trayId == null || s.trays.any { it.id == trayId && !it.isFull && !it.isFrozen }) {
            currentState = s.copy(activeTrayId = trayId)
        }
    }

    /** Returns true if [movingId] can occupy `(col, row, w, h)` without hitting bounds, tanks, or other trays. */
    fun canPlaceTray(movingId: String, col: Int, row: Int, w: Int, h: Int): Boolean =
        canPlace(currentState, movingId, col, row, w, h)

    fun trySlideTray(trayId: String, dCol: Int, dRow: Int): Boolean {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return false
        if (dCol == 0 && dRow == 0) return false
        val idx = s.trays.indexOfFirst { it.id == trayId && !it.isFull && !it.isFrozen }
        if (idx < 0) return false
        val tray = s.trays[idx]
        if (tray.axisLock == TrayAxisLock.HORIZONTAL && dRow != 0) return false
        if (tray.axisLock == TrayAxisLock.VERTICAL && dCol != 0) return false

        val nextCol = tray.col + dCol
        val nextRow = tray.row + dRow
        if (!canPlace(s, tray.id, nextCol, nextRow, tray.widthCells, tray.heightCells)) return false

        val updated = s.trays.toMutableList()
        updated[idx] = tray.copy(col = nextCol, row = nextRow)
        currentState = s.copy(trays = updated, activeTrayId = tray.id)
        return true
    }

    /** Steps [trayId] cell-by-cell toward ([targetCol], [targetRow]) without ever overlapping obstacles. */
    fun dragTrayToward(trayId: String, targetCol: Int, targetRow: Int) {
        if (currentState.outcome != Outcome.RUNNING) return
        repeat(8) {
            val tray = currentState.trays.firstOrNull { it.id == trayId && !it.isFull } ?: return
            val dx = targetCol - tray.col
            val dy = targetRow - tray.row
            if (dx == 0 && dy == 0) return

            val stepX = dx.coerceIn(-1, 1)
            val stepY = dy.coerceIn(-1, 1)
            val moved = if (kotlin.math.abs(dx) >= kotlin.math.abs(dy)) {
                (stepX != 0 && trySlideTray(trayId, stepX, 0)) ||
                    (stepY != 0 && trySlideTray(trayId, 0, stepY))
            } else {
                (stepY != 0 && trySlideTray(trayId, 0, stepY)) ||
                    (stepX != 0 && trySlideTray(trayId, stepX, 0))
            }
            if (!moved) return
        }
    }

    /** Advances fluid sand physics in every tank, drains matching sand into touching trays, and ticks timer. */
    fun step(): SandDropPuzzleState {
        var s = currentState
        if (s.outcome != Outcome.RUNNING) return s

        // 1. Advance fluid granular sand in each tank (fast flat IntArray, 2 substeps per frame).
        val updatedTanks = s.tanks.map { tank ->
            val buf = tank.grains.copyOf()
            for (sub in 0 until SUBSTEPS_PER_TICK) {
                stepFluidSand(buf, tank.grainWidth, tank.grainHeight, s.stepCount * SUBSTEPS_PER_TICK + sub)
            }
            tank.copy(grains = buf)
        }

        // 2. Any active tray directly below a tank (row == tankBottom) drains matching sand
        //    with generous funnel pull (±3 grain cols leeway) so sand flows naturally without stranding.
        val trays = s.trays.toMutableList()
        var newlyClearedCount = 0
        for (i in trays.indices) {
            val tray = trays[i]
            if (tray.isFull) {
                if (tray.pouringNow) trays[i] = tray.copy(pouringNow = false)
                continue
            }
            if (tray.isFrozen) {
                if (tray.pouringNow) trays[i] = tray.copy(pouringNow = false)
                continue
            }

            var totalDrained = 0
            val trayColor = tray.color.value

            for (tank in updatedTanks) {
                val tankBottomRow = tank.gridRow + tank.gridRowsSpan
                if (tray.row != tankBottomRow) continue
                val overlapStart = maxOf(tray.col, tank.gridCol)
                val overlapEnd = minOf(tray.col + tray.widthCells, tank.gridCol + tank.gridColsSpan)
                if (overlapStart >= overlapEnd) continue

                val gPerCell = tank.grainWidth.toFloat() / tank.gridColsSpan.toFloat()
                val minG = (((overlapStart - tank.gridCol) * gPerCell).toInt() - FUNNEL_LEEWAY_GRAINS)
                    .coerceIn(0, tank.grainWidth - 1)
                val maxG = (((overlapEnd - tank.gridCol) * gPerCell).toInt() - 1 + FUNNEL_LEEWAY_GRAINS)
                    .coerceIn(minG, tank.grainWidth - 1)

                val buf = tank.grains
                // Check bottom 3 grain rows for fluid, forgiving pouring.
                val rowsToScan = minOf(3, tank.grainHeight)
                for (dr in 0 until rowsToScan) {
                    val r = tank.grainHeight - 1 - dr
                    val rowOff = r * tank.grainWidth
                    val ltr = (s.stepCount + r) % 2 == 0
                    val range = if (ltr) minG..maxG else maxG downTo minG
                    for (c in range) {
                        if (totalDrained >= MAX_POUR_PER_TRAY_PER_TICK ||
                            tray.filled + totalDrained >= tray.capacity
                        ) {
                            break
                        }
                        val idx = rowOff + c
                        if (buf[idx] == trayColor) {
                            buf[idx] = 0
                            totalDrained++
                        }
                    }
                    if (totalDrained >= MAX_POUR_PER_TRAY_PER_TICK ||
                        tray.filled + totalDrained >= tray.capacity
                    ) {
                        break
                    }
                }
            }

            val nextFilled = tray.filled + totalDrained
            if (nextFilled >= tray.capacity) {
                newlyClearedCount++
            }
            trays[i] = tray.copy(
                filled = nextFilled,
                pouringNow = totalDrained > 0 && nextFilled < tray.capacity,
            )
        }

        if (newlyClearedCount > 0) {
            for (i in trays.indices) {
                val t = trays[i]
                if (t.freezeRemaining > 0) {
                    trays[i] = t.copy(freezeRemaining = (t.freezeRemaining - newlyClearedCount).coerceAtLeast(0))
                }
            }
        }

        val nextTicks = (s.remainingTicks - 1).coerceAtLeast(0)
        val allCleared = trays.all { it.isFull }
        val nextOutcome = when {
            allCleared -> Outcome.WON
            nextTicks <= 0 -> Outcome.LOST
            else -> Outcome.RUNNING
        }
        val nextActive = s.activeTrayId?.takeIf { id -> trays.any { it.id == id && !it.isFull } }

        s = s.copy(
            tanks = updatedTanks,
            trays = trays,
            activeTrayId = nextActive,
            remainingTicks = nextTicks,
            stepCount = s.stepCount + 1,
            outcome = nextOutcome,
        )
        currentState = s
        return s
    }

    /**
     * Loose, fluid cellular-automata sand step:
     * straight down -> ±1 diagonal -> ±2 shallow slide (giving a realistic flatter sand slope
     * instead of stiff 45° stairs that strand sand in corners).
     */
    private fun stepFluidSand(buf: IntArray, w: Int, h: Int, stepIdx: Int) {
        val ltr = (stepIdx and 1) == 0
        for (r in h - 2 downTo 0) {
            val rowOff = r * w
            val belowOff = (r + 1) * w
            val colRange = if (ltr) 0 until w else (w - 1) downTo 0
            for (c in colRange) {
                val g = buf[rowOff + c]
                if (g == 0) continue

                // 1. Straight down
                if (buf[belowOff + c] == 0) {
                    buf[belowOff + c] = g
                    buf[rowOff + c] = 0
                    continue
                }
                // 2. Diagonal ±1 (alternating parity)
                val firstDir = if (((stepIdx + r + c) and 1) == 0) -1 else 1
                val d1 = c + firstDir
                if (d1 in 0 until w && buf[belowOff + d1] == 0) {
                    buf[belowOff + d1] = g
                    buf[rowOff + c] = 0
                    continue
                }
                val d2 = c - firstDir
                if (d2 in 0 until w && buf[belowOff + d2] == 0) {
                    buf[belowOff + d2] = g
                    buf[rowOff + c] = 0
                    continue
                }
                // 3. Shallow ±2 slide for looser, more fluid sand leveling
                val s1 = c + firstDir * 2
                if (s1 in 0 until w && buf[rowOff + d1] == 0 && buf[belowOff + s1] == 0) {
                    buf[belowOff + s1] = g
                    buf[rowOff + c] = 0
                    continue
                }
                val s2 = c - firstDir * 2
                if (s2 in 0 until w && buf[rowOff + d2] == 0 && buf[belowOff + s2] == 0) {
                    buf[belowOff + s2] = g
                    buf[rowOff + c] = 0
                }
            }
        }
    }

    private fun canPlace(
        s: SandDropPuzzleState,
        movingId: String,
        col: Int,
        row: Int,
        w: Int,
        h: Int,
    ): Boolean {
        if (col < 0 || row < 0 || col + w > s.boardCols || row + h > s.boardRows) return false
        for (tank in s.tanks) {
            val ox = col < tank.gridCol + tank.gridColsSpan && col + w > tank.gridCol
            val oy = row < tank.gridRow + tank.gridRowsSpan && row + h > tank.gridRow
            if (ox && oy) return false
        }
        for (other in s.trays) {
            if (other.id == movingId || other.isFull) continue
            val ox = col < other.col + other.widthCells && col + w > other.col
            val oy = row < other.row + other.heightCells && row + h > other.row
            if (ox && oy) return false
        }
        return true
    }

    private data class TankBlueprint(val col: Int, val row: Int, val w: Int, val h: Int)
    private data class TrayBlueprint(
        val col: Int,
        val row: Int,
        val w: Int,
        val h: Int,
        val colorSlot: Int,
        val lock: TrayAxisLock = TrayAxisLock.FREE,
    )

    private fun generateLevel(seed: Long, levelIndex: Int): SandDropPuzzleState {
        var rng = mix64(seed + levelIndex.toLong() * 0x9E3779B97F4A7C15uL.toLong())

        // Distinct level archetypes varying grid size, tank count/layout, and tray sizes/shapes.
        val archetype = levelIndex % 4
        val boardCols: Int
        val boardRows: Int
        val tankBlueprints: List<TankBlueprint>
        val trayBlueprints: List<TrayBlueprint>
        val colorCount: Int

        when (archetype) {
            0 -> {
                // Classic 6x7: 1 wide top tank, mixed 2x2 + 2x1 + 1x2 trays.
                boardCols = 6
                boardRows = 7
                colorCount = 4
                tankBlueprints = listOf(TankBlueprint(0, 0, 6, 2))
                trayBlueprints = listOf(
                    TrayBlueprint(1, 2, 2, 2, colorSlot = 0),
                    TrayBlueprint(4, 2, 2, 1, colorSlot = 1),
                    TrayBlueprint(0, 5, 2, 2, colorSlot = 2),
                    TrayBlueprint(2, 5, 2, 2, colorSlot = 3),
                    TrayBlueprint(4, 4, 2, 2, colorSlot = 1),
                )
            }
            1 -> {
                // Twin-Tank 7x7: 2 separate top tanks (left 3-wide, right 3-wide, bottom at row 2).
                // Horizontal-locked trays sit on row 2 so they slide cleanly underneath both tanks!
                boardCols = 7
                boardRows = 7
                colorCount = 4
                tankBlueprints = listOf(
                    TankBlueprint(0, 0, 3, 2),
                    TankBlueprint(4, 0, 3, 2),
                )
                trayBlueprints = listOf(
                    TrayBlueprint(0, 2, 2, 1, colorSlot = 0, lock = TrayAxisLock.HORIZONTAL),
                    TrayBlueprint(5, 2, 2, 1, colorSlot = 1, lock = TrayAxisLock.HORIZONTAL),
                    TrayBlueprint(2, 3, 2, 2, colorSlot = 2),
                    TrayBlueprint(0, 5, 2, 2, colorSlot = 3),
                    TrayBlueprint(3, 5, 2, 2, colorSlot = 0),
                    TrayBlueprint(5, 5, 2, 2, colorSlot = 1),
                )
            }
            2 -> {
                // Split-Level Multi-Tank 7x8: top center tank + mid-left side tank + small & large trays.
                boardCols = 7
                boardRows = 8
                colorCount = 5
                tankBlueprints = listOf(
                    TankBlueprint(1, 0, 5, 2),
                    TankBlueprint(0, 4, 2, 2),
                )
                trayBlueprints = listOf(
                    TrayBlueprint(3, 2, 2, 2, colorSlot = 0),
                    TrayBlueprint(5, 2, 2, 1, colorSlot = 1),
                    TrayBlueprint(3, 4, 1, 2, colorSlot = 2),
                    TrayBlueprint(5, 4, 2, 2, colorSlot = 3),
                    TrayBlueprint(0, 6, 2, 2, colorSlot = 4),
                    TrayBlueprint(2, 6, 3, 1, colorSlot = 1),
                    TrayBlueprint(5, 6, 2, 2, colorSlot = 2),
                )
            }
            else -> {
                // Wide 8x8 Multi-Tank Challenge: 2 wide tanks + 6 colors + varied 1x1, 1x2, 2x1, 2x2, 3x1 trays.
                boardCols = 8
                boardRows = 8
                colorCount = 6
                tankBlueprints = listOf(
                    TankBlueprint(0, 0, 4, 2),
                    TankBlueprint(4, 0, 4, 2),
                )
                trayBlueprints = listOf(
                    TrayBlueprint(1, 2, 2, 2, colorSlot = 0),
                    TrayBlueprint(5, 2, 2, 1, colorSlot = 1, lock = TrayAxisLock.HORIZONTAL),
                    TrayBlueprint(0, 4, 1, 2, colorSlot = 2),
                    TrayBlueprint(2, 4, 3, 1, colorSlot = 3),
                    TrayBlueprint(6, 4, 2, 2, colorSlot = 4),
                    TrayBlueprint(0, 6, 2, 2, colorSlot = 5),
                    TrayBlueprint(3, 6, 2, 2, colorSlot = 1),
                    TrayBlueprint(6, 6, 2, 2, colorSlot = 2),
                )
            }
        }

        // Deterministic color permutation so every level feels fresh.
        val palette = (1..maxOf(colorCount, 6)).toMutableList()
        for (i in palette.lastIndex downTo 1) {
            rng = mix64(rng)
            val j = ((rng ushr 1) % (i + 1)).toInt()
            val tmp = palette[i]
            palette[i] = palette[j]
            palette[j] = tmp
        }

        val usedColors = trayBlueprints.map { palette[it.colorSlot % colorCount] }.distinct()
        val colorCounts = IntArray(13)

        // Fill each tank with fine layered sand dunes (`16` grains per grid cell wide/tall).
        val tanks = tankBlueprints.mapIndexed { tIdx, bp ->
            val gw = bp.w * GRAINS_PER_CELL
            val gh = bp.h * GRAINS_PER_CELL
            val grains = IntArray(gw * gh)
            val startRow = (gh * 0.14f).toInt()
            // Distribute subsets of usedColors across tanks so each tank has 2-4 vibrant layers.
            val tankColors = if (tankBlueprints.size == 1) {
                usedColors
            } else {
                usedColors.filterIndexed { idx, _ -> idx % tankBlueprints.size == tIdx || idx < 2 }
                    .ifEmpty { usedColors }
            }
            val nBands = tankColors.size.coerceAtLeast(1)
            for (c in 0 until gw) {
                val u = c.toDouble() / gw.toDouble()
                val wave = (kotlin.math.sin(u * kotlin.math.PI * 2.0 + levelIndex + tIdx) * 2.5).toInt()
                for (r in startRow until gh) {
                    val norm = ((r - startRow + wave).coerceAtLeast(0)).toDouble() /
                        (gh - startRow).coerceAtLeast(1).toDouble()
                    val band = (norm * nBands).toInt().coerceIn(0, nBands - 1)
                    // Put lower-index colors near the bottom so early accessible trays match immediately!
                    val colorVal = tankColors[nBands - 1 - band]
                    grains[r * gw + c] = colorVal
                    colorCounts[colorVal]++
                }
            }
            SandTank(
                id = "tank_${tIdx + 1}",
                gridCol = bp.col,
                gridRow = bp.row,
                gridColsSpan = bp.w,
                gridRowsSpan = bp.h,
                grainWidth = gw,
                grainHeight = gh,
                grains = grains,
            )
        }

        // Split each color's exact sand mass across trays of that color proportionally to tray area!
        val traysByColor = trayBlueprints.indices.groupBy { palette[trayBlueprints[it].colorSlot % colorCount] }
        val capacities = IntArray(trayBlueprints.size)
        for ((colorVal, indices) in traysByColor) {
            val totalMass = colorCounts[colorVal]
            val totalArea = indices.sumOf { trayBlueprints[it].w * trayBlueprints[it].h }.coerceAtLeast(1)
            var assigned = 0
            indices.forEachIndexed { pos, idx ->
                val cap = if (pos == indices.lastIndex) {
                    (totalMass - assigned).coerceAtLeast(1)
                } else {
                    val share = (totalMass * (trayBlueprints[idx].w * trayBlueprints[idx].h)) / totalArea
                    share.coerceAtLeast(1)
                }
                capacities[idx] = cap
                assigned += cap
            }
        }

        val frozenTrayBudget = if (levelIndex >= 2) (1 + (levelIndex - 2) / 3).coerceAtMost(2) else 0
        val trays = trayBlueprints.mapIndexed { idx, bp ->
            val colorVal = palette[bp.colorSlot % colorCount]
            val freeze = if (frozenTrayBudget > 0 && idx >= trayBlueprints.size - frozenTrayBudget && idx > 0) {
                if (levelIndex >= 4 && idx == trayBlueprints.lastIndex) 2 else 1
            } else {
                0
            }
            SandTray(
                id = "tray_${idx + 1}",
                color = ColorId(colorVal),
                col = bp.col,
                row = bp.row,
                widthCells = bp.w,
                heightCells = bp.h,
                capacity = capacities[idx],
                axisLock = bp.lock,
                freezeRemaining = freeze,
            )
        }

        val maxTicks = (BASE_TIME_TICKS - levelIndex * 240).coerceAtLeast(MIN_TIME_TICKS)
        return SandDropPuzzleState(
            levelIndex = levelIndex,
            boardCols = boardCols,
            boardRows = boardRows,
            tanks = tanks,
            trays = trays,
            activeTrayId = null,
            remainingTicks = maxTicks,
            maxTicks = maxTicks,
        )
    }

    private fun mix64(x: Long): Long {
        var z = x + 0x9E3779B97F4A7C15uL.toLong()
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9uL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBuL.toLong()
        return z xor (z ushr 31)
    }

    companion object {
        private const val GRAINS_PER_CELL = 16
        private const val SUBSTEPS_PER_TICK = 2
        private const val MAX_POUR_PER_TRAY_PER_TICK = 18
        private const val FUNNEL_LEEWAY_GRAINS = 3
        private const val BASE_TIME_TICKS = 60 * 180
        private const val MIN_TIME_TICKS = 60 * 90
    }
}
