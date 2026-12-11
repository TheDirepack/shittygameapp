package com.thedirepack.shittygameapp.modes.sandpits

import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of the sand-pits field.
 *
 * Invariants enforced at construction (including restores, so a corrupt snapshot fails fast):
 * - [cells] is row-major with exactly `width * height` entries; [width] and [height] are positive.
 * - Receivers are ordered by [PitReceiver.column], never overlap, and stay inside the field width.
 * - Grain conservation holds exactly: `grainsInitial == fieldGrains + grainsReceived + grainsLost`
 *   (in-flight grains at a state boundary are always zero; see [GrainConservation]).
 */
data class SandPitsState(
    val width: Int,
    val height: Int,
    val cells: List<SandPitsCell>,
    val receivers: List<PitReceiver>,
    val grainsInitial: Int,
    val grainsReceived: Int,
    val grainsLost: Int,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(width > 0 && height > 0) { "field dimensions must be positive" }
        require(cells.size == width * height) { "cells must contain exactly width * height entries" }
        require(grainsInitial >= 0 && grainsReceived >= 0 && grainsLost >= 0) { "grain counters must be non-negative" }
        require(grainsReceived + grainsLost <= grainsInitial) { "resolved grains exceed initial grain count" }
        val fieldGrains = cells.count { it is SandPitsCell.Grain }
        require(fieldGrains == grainsInitial - grainsReceived - grainsLost) {
            "grain conservation violated: field=$fieldGrains initial=$grainsInitial " +
                "received=$grainsReceived lost=$grainsLost (in-flight must be zero at rest)"
        }
        require(receivers.map { it.column } == receivers.map { it.column }.sorted()) {
            "receivers must be ordered by column"
        }
        for (receiver in receivers) {
            require(receiver.mouthEnd <= width) { "receiver ${receiver.id} extends past the field boundary" }
        }
        for (i in 0 until receivers.lastIndex) {
            val left = receivers[i]
            val next = receivers[i + 1]
            require(left.mouthEnd <= next.column) { "receivers ${left.id} and ${next.id} overlap" }
        }
    }

    val fieldGrains: Int get() = grainsInitial - grainsReceived - grainsLost

    fun cellAt(row: Int, column: Int): SandPitsCell {
        require(row in 0 until height && column in 0 until width) { "cell out of bounds" }
        return cells[row * width + column]
    }

    fun grains(): List<GridPosition> =
        cells.indices
            .filter { cells[it] is SandPitsCell.Grain }
            .map { GridPosition(it / width, it % width) }

    fun totalCapacity(): Int = receivers.sumOf { it.capacity }

    fun conservation(): GrainConservation = GrainConservation(
        initial = grainsInitial,
        field = fieldGrains,
        inFlight = grainsInitial - fieldGrains - grainsReceived - grainsLost,
        received = grainsReceived,
        declaredLoss = grainsLost,
    )
}
