package com.thedirepack.shittygameapp.modes.regionlogic

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/** Width and height of the fixed 4x4 board; regions are 2x2 boxes. */
const val REGION_LOGIC_SIZE = 4
const val REGION_LOGIC_CELLS = REGION_LOGIC_SIZE * REGION_LOGIC_SIZE
const val REGION_LOGIC_BOX = 2

/** A cell index in row-major order, 0..15. */
fun regionLogicIndex(row: Int, col: Int): Int = row * REGION_LOGIC_SIZE + col

/**
 * Immutable snapshot of the region-logic board.
 *
 * [cells] holds 16 row-major values; 0 means empty, 1..4 are digits.
 * [clues] holds the indices of immutable clue cells.
 * [conflicts] is derived from [cells]: every non-zero cell sharing a row, column
 * or 2x2 box with another cell of the same value is listed. Derived, so a restored
 * state is always self-consistent.
 * [movesMade] counts accepted actions for presentation/telemetry.
 */
data class RegionLogicState(
    val cells: List<Int>,
    val clues: Set<Int>,
    val movesMade: Int = 0,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(cells.size == REGION_LOGIC_CELLS) { "cells must hold $REGION_LOGIC_CELLS entries" }
        require(cells.all { it in 0..REGION_LOGIC_SIZE }) { "cell values must be in 0..$REGION_LOGIC_SIZE" }
        require(clues.all { it in cells.indices }) { "clue indices out of bounds" }
        require(clues.all { cells[it] != 0 }) { "clue cells must carry a value" }
    }

    val conflicts: Set<Int>
        get() = RegionLogicConstraints.conflicts(cells)

    fun valueAt(row: Int, col: Int): Int = cells[regionLogicIndex(row, col)]

    fun isClue(row: Int, col: Int): Boolean = regionLogicIndex(row, col) in clues
}

/** Player intents. Coordinates are cell coordinates, not pixels. */
sealed interface RegionLogicAction {
    data class Assign(val row: Int, val col: Int, val value: Int) : RegionLogicAction
    data class Clear(val row: Int, val col: Int) : RegionLogicAction
}

/**
 * Change records for [com.thedirepack.shittygameapp.core.GameStepResult].
 * Region logic is fully discrete, so [RegionLogicController.step] never emits any.
 */
sealed interface RegionLogicChange
