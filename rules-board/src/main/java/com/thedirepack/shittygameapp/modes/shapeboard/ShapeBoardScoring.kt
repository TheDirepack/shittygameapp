package com.thedirepack.shittygameapp.modes.shapeboard

/**
 * Scoring policy: points come from placed cells and from cleared lines, with a bonus
 * for clearing several lines in one placement.
 *
 * Line and column clears resolve through [ShapeBoardRules.clearedCells], where a cell
 * at a row/column intersection is removed exactly once; scoring counts LINES, so a
 * shared intersection cell never counts twice anywhere.
 */
object ShapeBoardScoring {
    const val LINE_SCORE = 10L
    const val MULTI_LINE_BONUS = 5L

    /** Points for one accepted placement: the number of cells it laid down. */
    fun placementScore(placedCells: Int): Long {
        require(placedCells >= 0) { "placedCells must be non-negative, was $placedCells" }
        return placedCells.toLong()
    }

    /** Points for clearing [linesCleared] lines in one placement, including the multi-line bonus. */
    fun clearScore(linesCleared: Int): Long {
        require(linesCleared >= 0) { "linesCleared must be non-negative, was $linesCleared" }
        if (linesCleared == 0) return 0L
        return LINE_SCORE * linesCleared + MULTI_LINE_BONUS * (linesCleared - 1L)
    }
}
