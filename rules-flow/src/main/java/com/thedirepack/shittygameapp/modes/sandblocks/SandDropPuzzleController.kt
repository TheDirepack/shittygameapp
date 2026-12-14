package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GranularSandPhysics
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid

/** Optional axis restriction on a sliding sand tray (matches Play Store ↔ sliders). */
enum class TrayAxisLock {
    FREE,
    HORIZONTAL,
    VERTICAL,
}

/** A hollow colored tray/box on the 2D sliding grid beneath the sand tank. */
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
) {
    val isFull: Boolean get() = filled >= capacity
    val fillFraction: Float get() = if (capacity <= 0) 1f else (filled.toFloat() / capacity).coerceIn(0f, 1f)

    fun occupies(c: Int, r: Int): Boolean =
        c in col until (col + widthCells) && r in row until (row + heightCells)
}

/**
 * Immutable state of a Rollic-style **Sand Blocks: Drop Puzzle** level:
 * a compact fine-grained sand tank at the top above a 2D sliding-tray grid.
 */
data class SandDropPuzzleState(
    val levelIndex: Int,
    val tankWidth: Int,
    val tankHeight: Int,
    val tankGrid: PixelGrid,
    val gridCols: Int,
    val gridRows: Int,
    val trays: List<SandTray>,
    val activeTrayId: String?,
    val remainingTicks: Int,
    val maxTicks: Int,
    val stepCount: Int = 0,
    val outcome: Outcome = Outcome.RUNNING,
) {
    val remainingGrains: Int get() = tankGrid.pixels.count { it != null }
    val clearedTrays: Int get() = trays.count { it.isFull }
    val secondsLeft: Int get() = ((remainingTicks + 59) / 60).coerceAtLeast(0)
}

/**
 * Rollic-style "Sand Blocks: Drop Puzzle" controller.
 *
 * Composes a compact top fine-sand tank (driven by shared [GranularSandPhysics]) with a
 * 2D sliding-block grid below. Players slide hollow colored trays in 2D without overlapping
 * other trays; when a tray touches row 0 directly beneath matching sand in the tank, those
 * grains pour into the tray until it hits 100% and clears off the grid.
 */
class SandDropPuzzleController(
    seed: Long,
    levelIndex: Int = 0,
    val tankWidth: Int = DEFAULT_TANK_WIDTH,
    val tankHeight: Int = DEFAULT_TANK_HEIGHT,
) {
    private val physics = GranularSandPhysics()
    private var currentState: SandDropPuzzleState = generateLevel(seed, levelIndex)

    val state: SandDropPuzzleState get() = currentState

    fun selectTray(trayId: String?) {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return
        if (trayId == null || s.trays.any { it.id == trayId && !it.isFull }) {
            currentState = s.copy(activeTrayId = trayId)
        }
    }

    /** Attempts a single-cell orthogonal step for [trayId], respecting bounds, axis locks, and tray collisions. */
    fun trySlideTray(trayId: String, dCol: Int, dRow: Int): Boolean {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return false
        if (dCol == 0 && dRow == 0) return false
        val idx = s.trays.indexOfFirst { it.id == trayId && !it.isFull }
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

    /**
     * Smoothly steps [trayId] cell-by-cell toward ([targetCol], [targetRow]) along unobstructed
     * paths (sliding cleanly around corners without ever overlapping another tray).
     */
    fun dragTrayToward(trayId: String, targetCol: Int, targetRow: Int) {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return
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

    /** Advances tank sand physics, pours matching sand into row-0 trays, and ticks the countdown timer. */
    fun step(): SandDropPuzzleState {
        var s = currentState
        if (s.outcome != Outcome.RUNNING) return s

        // 1. Run 2 cellular-automata substeps in the top sand tank.
        var tank = s.tankGrid
        for (sub in 0 until SUBSTEPS_PER_TICK) {
            tank = physics.stepOnce(tank, stepIndex = s.stepCount * SUBSTEPS_PER_TICK + sub).grid
        }

        // 2. Any active tray touching row 0 vacuums matching sand from the bottom of the tank
        //    within the tray's horizontal span.
        val pixels = tank.pixels.toMutableList()
        val trays = s.trays.toMutableList()
        val colsPerCell = s.tankWidth.toFloat() / s.gridCols.toFloat()

        for (i in trays.indices) {
            val tray = trays[i]
            if (tray.isFull) {
                if (tray.pouringNow) trays[i] = tray.copy(pouringNow = false)
                continue
            }
            if (tray.row != 0) {
                if (tray.pouringNow) trays[i] = tray.copy(pouringNow = false)
                continue
            }

            val minTankCol = (tray.col * colsPerCell).toInt().coerceIn(0, s.tankWidth - 1)
            val maxTankCol = (((tray.col + tray.widthCells) * colsPerCell).toInt() - 1)
                .coerceIn(minTankCol, s.tankWidth - 1)

            var drained = 0
            // Scan the bottom 2 grain rows under this tray's opening (alternating horizontal direction).
            val scanRows = intArrayOf(s.tankHeight - 1, (s.tankHeight - 2).coerceAtLeast(0))
            for (r in scanRows) {
                val rowOff = r * s.tankWidth
                val leftToRight = (s.stepCount + r) % 2 == 0
                val colRange = if (leftToRight) minTankCol..maxTankCol else maxTankCol downTo minTankCol
                for (c in colRange) {
                    if (drained >= MAX_POUR_PER_TRAY_PER_TICK || tray.filled + drained >= tray.capacity) break
                    val idx = rowOff + c
                    if (pixels[idx] == tray.color) {
                        pixels[idx] = null
                        drained++
                    }
                }
                if (drained >= MAX_POUR_PER_TRAY_PER_TICK || tray.filled + drained >= tray.capacity) break
            }

            trays[i] = tray.copy(
                filled = tray.filled + drained,
                pouringNow = drained > 0 && (tray.filled + drained) < tray.capacity,
            )
        }

        val updatedTank = PixelGrid(s.tankWidth, s.tankHeight, pixels)
        val nextTicks = (s.remainingTicks - 1).coerceAtLeast(0)
        val allCleared = trays.all { it.isFull }
        val nextOutcome = when {
            allCleared -> Outcome.WON
            nextTicks <= 0 -> Outcome.LOST
            else -> Outcome.RUNNING
        }
        val nextActive = s.activeTrayId?.takeIf { id -> trays.any { it.id == id && !it.isFull } }

        s = s.copy(
            tankGrid = updatedTank,
            trays = trays,
            activeTrayId = nextActive,
            remainingTicks = nextTicks,
            stepCount = s.stepCount + 1,
            outcome = nextOutcome,
        )
        currentState = s
        return s
    }

    private fun canPlace(
        s: SandDropPuzzleState,
        movingId: String,
        col: Int,
        row: Int,
        w: Int,
        h: Int,
    ): Boolean {
        if (col < 0 || row < 0 || col + w > s.gridCols || row + h > s.gridRows) return false
        for (other in s.trays) {
            if (other.id == movingId || other.isFull) continue
            val overlapX = col < other.col + other.widthCells && col + w > other.col
            val overlapY = row < other.row + other.heightCells && row + h > other.row
            if (overlapX && overlapY) return false
        }
        return true
    }

    private fun generateLevel(seed: Long, levelIndex: Int): SandDropPuzzleState {
        var rng = mix64(seed + levelIndex.toLong() * 0x9E3779B97F4A7C15uL.toLong())
        val gridCols = 6
        val gridRows = if (levelIndex < 2) 5 else 6
        val colorCount = (4 + levelIndex / 2).coerceAtMost(6)

        // Build colorful layered sand waves in the top tank (bottom colors on left/right, upper layers on top).
        val pixels = MutableList<ColorId?>(tankWidth * tankHeight) { null }
        val colorCounts = IntArray(colorCount + 1)

        // Pick a deterministic permutation of colors 1..colorCount.
        val palette = (1..colorCount).toMutableList()
        for (i in palette.lastIndex downTo 1) {
            rng = mix64(rng)
            val j = ((rng ushr 1) % (i + 1)).toInt()
            val tmp = palette[i]
            palette[i] = palette[j]
            palette[j] = tmp
        }

        val cBottomLeft = palette[0]
        val cBottomRight = palette[1]
        val cMid = palette[2]
        val cTop = palette[3]
        val cExtra1 = if (colorCount >= 5) palette[4] else cTop
        val cExtra2 = if (colorCount >= 6) palette[5] else cMid

        val startRow = (tankHeight * 0.14f).toInt()
        for (c in 0 until tankWidth) {
            val u = c.toDouble() / tankWidth.toDouble()
            // Gentle wavy dunes like Play Store shot_1.png.
            val wave1 = (kotlin.math.sin(u * kotlin.math.PI * 2.0 + levelIndex) * 3.0).toInt()
            val wave2 = (kotlin.math.cos(u * kotlin.math.PI * 1.5 - levelIndex) * 3.0).toInt()
            val topEnd = (tankHeight * 0.42f).toInt() + wave1
            val midEnd = (tankHeight * 0.74f).toInt() + wave2

            for (r in startRow until tankHeight) {
                val colorVal = when {
                    r < topEnd -> if (colorCount >= 5 && u > 0.52) cExtra1 else cTop
                    r < midEnd -> if (colorCount >= 6 && u < 0.42) cExtra2 else cMid
                    else -> if (u < 0.5) cBottomLeft else cBottomRight
                }
                pixels[r * tankWidth + c] = ColorId(colorVal)
                colorCounts[colorVal]++
            }
        }

        // Place trays on the 2D grid below the tank with guaranteed maneuvering space at row 0..1.
        // Every color's total tray capacity equals its exact grain count in the tank.
        val trays = mutableListOf<SandTray>()
        val occupied = Array(gridRows) { BooleanArray(gridCols) }

        fun reserve(c: Int, r: Int, w: Int, h: Int): Boolean {
            if (c < 0 || r < 0 || c + w > gridCols || r + h > gridRows) return false
            for (rr in r until r + h) {
                for (cc in c until c + w) {
                    if (occupied[rr][cc]) return false
                }
            }
            for (rr in r until r + h) {
                for (cc in c until c + w) {
                    occupied[rr][cc] = true
                }
            }
            return true
        }

        // Candidate tray slots arranged like shot_1.png: open corridor near row 0, trays nested below.
        data class SlotSpec(val col: Int, val row: Int, val w: Int, val h: Int, val lock: TrayAxisLock = TrayAxisLock.FREE)

        val candidateSlots = if (levelIndex == 0) {
            listOf(
                SlotSpec(1, 1, 2, 2), // easy access to top
                SlotSpec(2, 3, 2, 2),
                SlotSpec(0, 3, 2, 2),
                SlotSpec(4, 3, 2, 2),
            )
        } else {
            listOf(
                SlotSpec(0, 1, 2, 2),
                SlotSpec(4, 1, 2, 2),
                SlotSpec(2, 2, 2, 2),
                SlotSpec(0, 3, 2, 2),
                SlotSpec(4, 3, 2, 2),
                SlotSpec(2, 4, 2, 1, if (levelIndex >= 2) TrayAxisLock.HORIZONTAL else TrayAxisLock.FREE),
            )
        }

        var trayCounter = 0
        for (colorVal in palette) {
            val totalMass = colorCounts[colorVal]
            if (totalMass <= 0) continue
            val slot = candidateSlots.firstOrNull { reserve(it.col, it.row, it.w, it.h) }
            if (slot != null) {
                trayCounter++
                trays += SandTray(
                    id = "tray_$trayCounter",
                    color = ColorId(colorVal),
                    col = slot.col,
                    row = slot.row,
                    widthCells = slot.w,
                    heightCells = slot.h,
                    capacity = totalMass,
                    axisLock = slot.lock,
                )
            } else {
                // Fallback: place a 1x2 or 1x1 tray in any free cell.
                outer@ for (r in gridRows - 1 downTo 1) {
                    for (c in 0 until gridCols) {
                        if (reserve(c, r, 1, 1)) {
                            trayCounter++
                            trays += SandTray(
                                id = "tray_$trayCounter",
                                color = ColorId(colorVal),
                                col = c,
                                row = r,
                                widthCells = 1,
                                heightCells = 1,
                                capacity = totalMass,
                            )
                            break@outer
                        }
                    }
                }
            }
        }

        val maxTicks = (BASE_TIME_TICKS - levelIndex * 300).coerceAtLeast(MIN_TIME_TICKS)
        return SandDropPuzzleState(
            levelIndex = levelIndex,
            tankWidth = tankWidth,
            tankHeight = tankHeight,
            tankGrid = PixelGrid(tankWidth, tankHeight, pixels),
            gridCols = gridCols,
            gridRows = gridRows,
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
        const val DEFAULT_TANK_WIDTH = 96
        const val DEFAULT_TANK_HEIGHT = 40
        private const val SUBSTEPS_PER_TICK = 2
        private const val MAX_POUR_PER_TRAY_PER_TICK = 14
        private const val BASE_TIME_TICKS = 60 * 180 // 3:00 like Play Store screenshots
        private const val MIN_TIME_TICKS = 60 * 90   // 1:30 floor
    }
}
