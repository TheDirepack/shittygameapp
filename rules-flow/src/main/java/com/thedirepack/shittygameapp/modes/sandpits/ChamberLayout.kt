package com.thedirepack.shittygameapp.modes.sandpits

import java.util.Random

/** A single recipe for a generated sand-pits chamber. */
internal data class ChamberPlan(
    val index: Int,
    val color: Int,
    /** Left column of the chamber's grain columns and of its solution receiver position. */
    val column: Int,
    /** Number of grains stacked in this chamber (top-filled, left-to-right by column). */
    val grainCount: Int,
)

/** A fully resolved, deterministic layout for one generated level. */
internal data class ChamberLayout(
    val width: Int,
    val height: Int,
    val cells: List<SandPitsCell>,
    val chambers: List<ChamberPlan>,
    /** Receivers in their initial (possibly scrambled) left-to-right order. */
    val receivers: List<PitReceiver>,
    /** Total grains in the field; equals total receiver capacity. */
    val grainCount: Int,
)

/**
 * Builds simple, reachable chamber levels: one walled chamber per pit, each holding a single
 * grain color, with a 3-wide mouth aligned under the chamber. Receivers start scrambled by a
 * bounded, order-preserving offset; the generator replays the alignment as witness steps.
 */
internal object ChamberLayoutBuilder {
    const val MOUTH_WIDTH = 3
    const val STRIDE = MOUTH_WIDTH + 1 // chamber interior plus one wall column
    const val MAX_CHAMBERS = 4
    const val HEADROOM_ROWS = 4
    const val MAX_GRAINS_PER_CHAMBER = 9

    fun build(seed: Long, levelIndex: Int): ChamberLayout {
        val rng = Random(mixSeed(seed, levelIndex))
        val chamberCount = 1 + minOf(levelIndex, MAX_CHAMBERS - 1)
        val grainsPerChamber = 4 + minOf(levelIndex, MAX_GRAINS_PER_CHAMBER - 4)
        val width = chamberCount * STRIDE + 1
        val height = grainsPerChamber + HEADROOM_ROWS
        val colorBase = Math.floorMod(levelIndex + seed.toInt(), 6)

        val cells = MutableList<SandPitsCell>(width * height) { SandPitsCell.Empty }
        for (wallColumn in 0 until width step STRIDE) {
            for (row in 0 until height) {
                cells[row * width + wallColumn] = SandPitsCell.Wall
            }
        }

        // Place grains top-filled per chamber column so stacks look natural and never exceed headroom.
        val chambers = mutableListOf<ChamberPlan>()
        var grainCount = 0
        for (chamber in 0 until chamberCount) {
            val column = chamber * STRIDE + 1
            val color = 1 + Math.floorMod(colorBase + chamber, 6)
            val columnHeights = IntArray(MOUTH_WIDTH)
            repeat(grainsPerChamber) {
                val offset = rng.nextInt(MOUTH_WIDTH)
                val row = columnHeights[offset]
                columnHeights[offset] = row + 1
                cells[row * width + column + offset] = SandPitsCell.Grain(color)
            }
            chambers += ChamberPlan(index = chamber, color = color, column = column, grainCount = grainsPerChamber)
            grainCount += grainsPerChamber
        }

        // Scramble receiver starts with bounded, order-preserving offsets (gap never drops below zero).
        val deltas = IntArray(chamberCount) { rng.nextInt(3) - 1 }
        for (i in 1 until chamberCount) {
            if (deltas[i] < deltas[i - 1] - 1) deltas[i] = deltas[i - 1] - 1
        }
        val receivers = chambers.mapIndexed { index, chamber ->
            PitReceiver(
                id = "pit-${index + 1}",
                color = chamber.color,
                column = chamber.column + deltas[index],
                mouthWidth = MOUTH_WIDTH,
                capacity = chamber.grainCount,
                filled = 0,
            )
        }

        return ChamberLayout(
            width = width,
            height = height,
            cells = cells,
            chambers = chambers,
            receivers = receivers,
            grainCount = grainCount,
        )
    }

    /** Deterministic seed mixing; stable across JVMs for a given (seed, levelIndex) pair. */
    fun mixSeed(seed: Long, levelIndex: Int): Long =
        seed * 6364136223846793005L + levelIndex * -7046029254386353131L + 1442695040888963407L
}
