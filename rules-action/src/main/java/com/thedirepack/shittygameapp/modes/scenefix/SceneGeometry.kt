package com.thedirepack.shittygameapp.modes.scenefix

/** Deterministic cell-set builders for the authored scene templates. All builders clip nothing; callers keep shapes in bounds. */
internal object SceneGeometry {

    fun rect(top: Int, left: Int, bottom: Int, right: Int): Set<SceneCell> =
        (top..bottom).flatMap { row -> (left..right).map { col -> SceneCell(row, col) } }.toSet()

    /** Filled ellipse inscribed in the bounding box [centerRow - radiusRow, centerRow + radiusRow] x [centerCol - radiusCol, centerCol + radiusCol]. */
    fun ellipse(centerRow: Int, centerCol: Int, radiusRow: Int, radiusCol: Int): Set<SceneCell> {
        val cells = mutableSetOf<SceneCell>()
        for (row in centerRow - radiusRow..centerRow + radiusRow) {
            for (col in centerCol - radiusCol..centerCol + radiusCol) {
                val dr = (row - centerRow).toDouble() / radiusRow
                val dc = (col - centerCol).toDouble() / radiusCol
                if (dr * dr + dc * dc <= 1.0) {
                    cells += SceneCell(row, col)
                }
            }
        }
        return cells
    }

    /** Diamond (Manhattan-distance ball) of Chebyshev radius [radius]. */
    fun diamond(centerRow: Int, centerCol: Int, radius: Int): Set<SceneCell> {
        val cells = mutableSetOf<SceneCell>()
        for (row in centerRow - radius..centerRow + radius) {
            for (col in centerCol - radius..centerCol + radius) {
                if (kotlin.math.abs(row - centerRow) + kotlin.math.abs(col - centerCol) <= radius) {
                    cells += SceneCell(row, col)
                }
            }
        }
        return cells
    }

    /** Plus/cross shape: vertical and horizontal bars of half-length [arm]. */
    fun plus(centerRow: Int, centerCol: Int, arm: Int): Set<SceneCell> =
        ((centerRow - arm..centerRow + arm).map { SceneCell(it, centerCol) } +
            (centerCol - arm..centerCol + arm).map { SceneCell(centerRow, it) })
            .toSet()

    fun cells(vararg cells: SceneCell): Set<SceneCell> = cells.toSet()

    fun translate(cells: Set<SceneCell>, dRow: Int, dCol: Int, height: Int, width: Int): Set<SceneCell> {
        val canMove = cells.all {
            it.row + dRow in 0 until height && it.col + dCol in 0 until width
        }
        if (!canMove) return cells
        return cells.map { SceneCell(it.row + dRow, it.col + dCol) }.toSet()
    }
}
