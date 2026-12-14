package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GranularSandPhysics
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid

/** A draggable colored sand-catching pit along the bottom rail of a Drop Puzzle level. */
data class SandDropPit(
    val id: String,
    val color: ColorId,
    val centerX: Int,
    val halfWidth: Int,
    val capacity: Int,
    val filled: Int = 0,
    val shapeIndex: Int = 0,
) {
    val minX: Int get() = centerX - halfWidth
    val maxX: Int get() = centerX + halfWidth
    val isFull: Boolean get() = filled >= capacity
    val fillFraction: Float get() = if (capacity <= 0) 1f else (filled.toFloat() / capacity).coerceIn(0f, 1f)
}

/** Immutable state of a Rollic-style fine-grained Sand Blocks: Drop Puzzle level. */
data class SandDropPuzzleState(
    val levelIndex: Int,
    val width: Int,
    val height: Int,
    val grid: PixelGrid,
    val walls: BooleanArray,
    val pits: List<SandDropPit>,
    val activePitId: String?,
    val remainingTicks: Int,
    val maxTicks: Int,
    val stepCount: Int = 0,
    val outcome: Outcome = Outcome.RUNNING,
) {
    val remainingGrains: Int get() = grid.pixels.count { it != null }
    val clearedPits: Int get() = pits.count { it.isFull }
    val secondsLeft: Int get() = ((remainingTicks + 59) / 60).coerceAtLeast(0)
}

/**
 * Rollic-style "Sand Blocks: Drop Puzzle" controller backed by shared [GranularSandPhysics].
 *
 * Fine colored sand blocks rest inside a 96x128 grain chamber above draggable colored pits.
 * Sliding a pit beneath a matching sand stream drains matching grains from the bottom row
 * into that pit while holding back mismatched colors. Filling every pit before the timer
 * expires wins the level.
 */
class SandDropPuzzleController(
    seed: Long,
    levelIndex: Int = 0,
    val width: Int = DEFAULT_WIDTH,
    val height: Int = DEFAULT_HEIGHT,
) {
    private val physics = GranularSandPhysics()
    private var currentState: SandDropPuzzleState = generateLevel(seed, levelIndex)

    val state: SandDropPuzzleState get() = currentState

    fun selectPit(pitId: String?) {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return
        if (pitId == null || s.pits.any { it.id == pitId && !it.isFull }) {
            currentState = s.copy(activePitId = pitId)
        }
    }

    /**
     * Moves [pitId] (or the currently active pit) horizontally to [targetCenterX],
     * clamped to chamber bounds and non-overlapping with every other active pit.
     */
    fun movePitTo(pitId: String?, targetCenterX: Int) {
        val s = currentState
        if (s.outcome != Outcome.RUNNING) return
        val id = pitId ?: s.activePitId ?: s.pits.firstOrNull { !it.isFull }?.id ?: return
        val idx = s.pits.indexOfFirst { it.id == id && !it.isFull }
        if (idx < 0) return
        val pit = s.pits[idx]

        var minAllowed = pit.halfWidth
        var maxAllowed = s.width - 1 - pit.halfWidth
        for (other in s.pits) {
            if (other.id == pit.id || other.isFull) continue
            if (other.centerX < pit.centerX) {
                minAllowed = maxOf(minAllowed, other.maxX + 1 + pit.halfWidth)
            } else if (other.centerX > pit.centerX) {
                maxAllowed = minOf(maxAllowed, other.minX - 1 - pit.halfWidth)
            }
        }
        val clamped = if (minAllowed <= maxAllowed) {
            targetCenterX.coerceIn(minAllowed, maxAllowed)
        } else {
            pit.centerX
        }
        if (clamped == pit.centerX && s.activePitId == id) return
        val updated = s.pits.toMutableList()
        updated[idx] = pit.copy(centerX = clamped)
        currentState = s.copy(pits = updated, activePitId = id)
    }

    /** Advances granular sand physics, drains matching bottom-row grains into aligned pits, and ticks the timer. */
    fun step(): SandDropPuzzleState {
        var s = currentState
        if (s.outcome != Outcome.RUNNING) return s

        // 1. Run 3 granular sand substeps per 60fps frame for smooth, fluid sand flow.
        var grid = s.grid
        for (sub in 0 until SUBSTEPS_PER_TICK) {
            grid = physics.stepOnce(grid, stepIndex = s.stepCount * SUBSTEPS_PER_TICK + sub, walls = s.walls).grid
        }

        // 2. Drain bottom-row grains into matching open pits aligned underneath.
        val pixels = grid.pixels.toMutableList()
        val pits = s.pits.toMutableList()
        val bottomRowOffset = (s.height - 1) * s.width

        for (i in pits.indices) {
            var pit = pits[i]
            if (pit.isFull) continue
            var drained = 0
            val lo = pit.minX.coerceIn(0, s.width - 1)
            val hi = pit.maxX.coerceIn(0, s.width - 1)
            for (col in lo..hi) {
                if (drained >= MAX_DRAIN_PER_PIT_PER_TICK || pit.filled + drained >= pit.capacity) break
                val idx = bottomRowOffset + col
                if (pixels[idx] == pit.color) {
                    pixels[idx] = null
                    drained++
                }
            }
            if (drained > 0) {
                pit = pit.copy(filled = pit.filled + drained)
                pits[i] = pit
            }
        }

        val updatedGrid = PixelGrid(s.width, s.height, pixels)
        val nextTicks = (s.remainingTicks - 1).coerceAtLeast(0)
        val allCleared = pits.all { it.isFull }
        val nextOutcome = when {
            allCleared -> Outcome.WON
            nextTicks <= 0 -> Outcome.LOST
            else -> Outcome.RUNNING
        }
        val activeId = s.activePitId?.takeIf { id -> pits.any { it.id == id && !it.isFull } }
            ?: pits.firstOrNull { !it.isFull }?.id

        s = s.copy(
            grid = updatedGrid,
            pits = pits,
            activePitId = activeId,
            remainingTicks = nextTicks,
            stepCount = s.stepCount + 1,
            outcome = nextOutcome,
        )
        currentState = s
        return s
    }

    private fun generateLevel(seed: Long, levelIndex: Int): SandDropPuzzleState {
        var rng = mix64(seed + levelIndex.toLong() * 0x9E3779B97F4A7C15uL.toLong())
        val colorCount = (3 + levelIndex / 2).coerceAtMost(5)
        val pixels = MutableList<ColorId?>(width * height) { null }
        val walls = BooleanArray(width * height) { false }

        // Angled upper funnel shelves keep sand distributed vertically across the chamber
        // instead of collapsing into a flat pile at the bottom.
        val shelfRow = (height * 0.50f).toInt()
        val gapWidth = (width * 0.30f).toInt().coerceAtLeast(22)
        val leftEnd = (width - gapWidth) / 2
        val rightStart = leftEnd + gapWidth
        for (c in 0 until leftEnd) {
            val r = (shelfRow + c / 4).coerceIn(0, height - 14)
            walls[r * width + c] = true
            walls[(r + 1) * width + c] = true
        }
        for (c in rightStart until width) {
            val r = (shelfRow + (width - 1 - c) / 4).coerceIn(0, height - 14)
            walls[r * width + c] = true
            walls[(r + 1) * width + c] = true
        }

        // Fill 3 layered colored sand blocks across the upper 60% of the chamber.
        val blockRows = 3
        val colsPerRow = colorCount
        val counts = IntArray(colorCount + 1)
        val marginX = 4
        val usableW = width - marginX * 2
        val blockW = (usableW / colsPerRow).coerceAtLeast(10)
        val blockH = 20

        val colorOrder = (1..colorCount).toMutableList()
        for (br in 0 until blockRows) {
            for (i in colorOrder.lastIndex downTo 1) {
                rng = mix64(rng)
                val j = ((rng ushr 1) % (i + 1)).toInt()
                val tmp = colorOrder[i]
                colorOrder[i] = colorOrder[j]
                colorOrder[j] = tmp
            }
            val startY = 4 + br * (blockH + 2)
            for (bc in 0 until colsPerRow) {
                val color = ColorId(colorOrder[bc])
                val startX = marginX + bc * blockW + 1
                val endX = (startX + blockW - 2).coerceAtMost(width - marginX)
                for (r in startY until (startY + blockH).coerceAtMost(height - 16)) {
                    for (c in startX until endX) {
                        val idx = r * width + c
                        if (!walls[idx]) {
                            pixels[idx] = color
                            counts[color.value]++
                        }
                    }
                }
            }
        }

        // Size pits with generous spacing so they can slide without colliding immediately.
        val pitHalfW = ((width / (colorCount * 2 + 2))).coerceIn(8, 12)
        val spacing = width / (colorCount + 1)
        val pits = (1..colorCount).map { colorVal ->
            SandDropPit(
                id = "pit_$colorVal",
                color = ColorId(colorVal),
                centerX = (spacing * colorVal).coerceIn(pitHalfW, width - 1 - pitHalfW),
                halfWidth = pitHalfW,
                capacity = counts[colorVal],
                filled = 0,
                shapeIndex = (colorVal - 1) % SandBlocksPieces.SHAPE_COUNT,
            )
        }

        val maxTicks = (BASE_TIME_TICKS - levelIndex * 180).coerceAtLeast(MIN_TIME_TICKS)
        return SandDropPuzzleState(
            levelIndex = levelIndex,
            width = width,
            height = height,
            grid = PixelGrid(width, height, pixels),
            walls = walls,
            pits = pits,
            activePitId = pits.firstOrNull()?.id,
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
        const val DEFAULT_WIDTH = 96
        const val DEFAULT_HEIGHT = 128
        private const val SUBSTEPS_PER_TICK = 3
        private const val MAX_DRAIN_PER_PIT_PER_TICK = 10
        private const val BASE_TIME_TICKS = 60 * 55 // 55 seconds
        private const val MIN_TIME_TICKS = 60 * 30  // 30 seconds floor
    }
}
