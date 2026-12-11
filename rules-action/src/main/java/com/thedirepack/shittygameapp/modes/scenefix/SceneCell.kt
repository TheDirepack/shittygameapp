package com.thedirepack.shittygameapp.modes.scenefix

/** A cell on the scene grid. Row 0 is the top row; both coordinates are zero-based. */
data class SceneCell(val row: Int, val col: Int) : Comparable<SceneCell> {
    init {
        require(row >= 0) { "row must be >= 0, was $row" }
        require(col >= 0) { "col must be >= 0, was $col" }
    }

    override fun compareTo(other: SceneCell): Int =
        compareValuesBy(this, other, SceneCell::row, SceneCell::col)
}
