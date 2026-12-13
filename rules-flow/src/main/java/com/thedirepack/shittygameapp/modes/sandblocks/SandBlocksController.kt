package com.thedirepack.shittygameapp.modes.sandblocks

import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.GranularSandPhysics
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid

/**
 * Deterministic Sand Blocks (Sandtrix-style falling-sand polyomino) engine.
 *
 * Tick flow in [step]: flash countdown (if any) → two sand-physics substeps via
 * [GranularSandPhysics.stepOnce] → active-piece gravity → left-to-right color-span check
 * (only when the sand is quiescent) → spawn the next piece. A piece that cannot move down
 * dissolves into individual grains immediately.
 *
 * Randomness is a SplitMix64 generator carried in [SandBlocksState.rngState]; no
 * `java.util.Random` / `kotlin.random.Random` is used, so a run replays exactly from [seed].
 * [softDrop] is deliberately kept out of the state snapshot: it is a held-input flag, not a
 * property of the run.
 *
 * Scoring: clearing a span awards `clearedGrains * 10 + linesClearedSoFar * 25` (the line term
 * grows with the number of clears, acting as the combo bonus).
 */
class SandBlocksController(
    seed: Long,
    private val colorCount: Int = 4,
    val width: Int = 40,
    val height: Int = 64,
    val grainScale: Int = 4,
    restoredState: SandBlocksState? = null,
) {
    private val physics = GranularSandPhysics()
    private var softDrop: Boolean = false

    private var currentState: SandBlocksState = restoredState ?: freshState(seed)

    val state: SandBlocksState get() = currentState

    /** Moves the active piece horizontally by `deltaCells * grainScale` grains, if the target fits. */
    fun moveHorizontal(deltaCells: Int): SandBlocksState {
        var s = currentState
        if (s.outcome != Outcome.RUNNING || deltaCells == 0) return s
        val piece = s.activePiece ?: return s
        val moved = piece.copy(gridX = piece.gridX + deltaCells * s.grainScale)
        if (canOccupy(s.grid, moved)) {
            s = s.copy(activePiece = moved)
            currentState = s
        }
        return s
    }

    /** Rotates the active piece 90° clockwise if the rotated cells fit. */
    fun rotate(): SandBlocksState {
        var s = currentState
        if (s.outcome != Outcome.RUNNING) return s
        val piece = s.activePiece ?: return s
        val rotated = piece.copy(rotation = (piece.rotation + 1) % 4)
        if (canOccupy(s.grid, rotated)) {
            s = s.copy(activePiece = rotated)
            currentState = s
        }
        return s
    }

    /** Drops the active piece straight down until it rests, dissolves it into sand, and settles. */
    fun hardDrop(): SandBlocksState {
        var s = currentState
        if (s.outcome != Outcome.RUNNING) return s
        if (s.flashingIndices.isNotEmpty()) return s
        var piece = s.activePiece ?: return s
        while (canOccupy(s.grid, piece.copy(gridY = piece.gridY + 1))) {
            piece = piece.copy(gridY = piece.gridY + 1)
        }
        s = dissolve(s.copy(activePiece = piece), piece)
        s = s.copy(grid = physics.settle(s.grid))
        s = finishSandAndSpawn(s, quiescent = true)
        currentState = s
        return s
    }

    fun setSoftDrop(enabled: Boolean) {
        softDrop = enabled
    }

    /** Advances the simulation by one tick. */
    fun step(): SandBlocksState {
        var s = currentState
        if (s.outcome != Outcome.RUNNING) return s
        s = s.copy(stepCount = s.stepCount + 1)

        // 1. Flash countdown: the matched span is removed once the timer elapses.
        if (s.flashingIndices.isNotEmpty()) {
            val remaining = s.flashTicksRemaining - 1
            s = if (remaining > 0) {
                s.copy(flashTicksRemaining = remaining)
            } else {
                val cleared = s.flashingIndices.size
                val newLines = s.linesCleared + 1
                s.copy(
                    grid = physics.clearIndices(s.grid, s.flashingIndices),
                    flashingIndices = emptySet(),
                    flashTicksRemaining = 0,
                    score = s.score + cleared * POINTS_PER_GRAIN + (newLines - 1) * COMBO_BONUS,
                    linesCleared = newLines,
                )
            }
            currentState = s
            return s
        }

        // 2. Sand physics: two substeps per tick, alternating parity.
        val first = physics.stepOnce(s.grid, stepIndex = s.stepCount * 2)
        val second = physics.stepOnce(first.grid, stepIndex = s.stepCount * 2 + 1)
        s = s.copy(grid = second.grid)
        val quiescent = first.movedCount == 0 && second.movedCount == 0

        // 3. Active-piece gravity.
        var dissolvedThisTick = false
        val piece = s.activePiece
        if (piece != null) {
            val dropInterval = if (softDrop) 1 else DROP_TICKS
            if (s.stepCount % dropInterval == 0) {
                val lowered = piece.copy(gridY = piece.gridY + 1)
                if (canOccupy(s.grid, lowered)) {
                    s = s.copy(activePiece = lowered)
                } else {
                    s = dissolve(s, piece)
                    dissolvedThisTick = true
                }
            }
        }
        // Freshly dissolved grains have not had a chance to fall yet; defer span checks.
        val sandSettled = quiescent && !dissolvedThisTick

        // 4/5. Span detection (only when the sand is at rest) and spawning.
        s = finishSandAndSpawn(s, sandSettled)
        currentState = s
        return s
    }

    private fun finishSandAndSpawn(s: SandBlocksState, quiescent: Boolean): SandBlocksState {
        if (quiescent) {
            val spans = physics.findLeftToRightColorSpans(s.grid)
            if (spans.isNotEmpty()) {
                return s.copy(flashingIndices = spans, flashTicksRemaining = FLASH_TICKS)
            }
        }
        if (s.activePiece == null) return spawn(s)
        return s
    }

    private fun spawn(s: SandBlocksState): SandBlocksState {
        val cells = SandBlocksPieces.rotatedCells(s.nextShapeIndex, 0)
        val shapeColumns = cells.maxOf { it.column } + 1
        val gridX = (s.width - shapeColumns * s.grainScale) / 2
        val piece = ActiveSandPiece(
            shapeIndex = s.nextShapeIndex,
            rotation = 0,
            color = s.nextColor,
            gridX = gridX,
            gridY = 0,
        )
        val blocked = piece.occupiedGrainCells(s.grainScale).any { cell ->
            cell.row !in 0 until s.height || cell.column !in 0 until s.width ||
                s.grid.get(cell) != null
        }
        if (blocked) {
            return s.copy(activePiece = null, outcome = Outcome.LOST)
        }
        return drawNext(s.copy(activePiece = piece))
    }

    private fun dissolve(s: SandBlocksState, piece: ActiveSandPiece): SandBlocksState {
        val pixels = s.grid.pixels.toMutableList()
        for (cell in piece.occupiedGrainCells(s.grainScale)) {
            if (cell.row in 0 until s.height && cell.column in 0 until s.width) {
                pixels[cell.row * s.width + cell.column] = piece.color
            }
        }
        return s.copy(
            grid = PixelGrid(s.width, s.height, pixels),
            activePiece = null,
        )
    }

    private fun canOccupy(grid: PixelGrid, piece: ActiveSandPiece): Boolean =
        piece.occupiedGrainCells(grainScale).all { cell ->
            cell.row in 0 until grid.height &&
                cell.column in 0 until grid.width &&
                grid.get(cell) == null
        }

    private fun freshState(seed: Long): SandBlocksState {
        var s = SandBlocksState(
            width = width,
            height = height,
            grainScale = grainScale,
            grid = PixelGrid.empty(width, height),
            activePiece = null,
            nextShapeIndex = 0,
            nextColor = ColorId(1),
            rngState = seed,
        )
        s = drawNext(s)   // seed the first next-piece preview
        s = spawn(s)      // spawn the first piece
        return s
    }

    /** Advances the carried SplitMix64 state and draws the next shape/color. */
    private fun drawNext(s: SandBlocksState): SandBlocksState {
        val (rngAfterShape, shapeValue) = splitMix64(s.rngState)
        val (rngAfterColor, colorValue) = splitMix64(rngAfterShape)
        val shape = (shapeValue and Long.MAX_VALUE).mod(SandBlocksPieces.SHAPE_COUNT.toLong()).toInt()
        val color = 1 + (colorValue and Long.MAX_VALUE).mod(colorCount.toLong()).toInt()
        return s.copy(
            rngState = rngAfterColor,
            nextShapeIndex = shape,
            nextColor = ColorId(color),
        )
    }

    private fun splitMix64(state: Long): Pair<Long, Long> {
        val newState = state + GOLDEN_GAMMA
        var z = newState
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        z = z xor (z ushr 31)
        return newState to z
    }

    private companion object {
        const val DROP_TICKS = 3
        const val FLASH_TICKS = 8
        const val POINTS_PER_GRAIN = 10
        const val COMBO_BONUS = 25
        val GOLDEN_GAMMA: Long = 0x9E3779B97F4A7C15uL.toLong()
        val MIX_1: Long = 0xBF58476D1CE4E5B9uL.toLong()
        val MIX_2: Long = 0x94D049BB133111EBuL.toLong()
    }
}
