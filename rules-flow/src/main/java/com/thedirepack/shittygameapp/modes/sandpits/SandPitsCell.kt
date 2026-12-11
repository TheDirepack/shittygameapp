package com.thedirepack.shittygameapp.modes.sandpits

/** A single bounded sand-pit field cell. Row 0 is the top; gravity increases the row index. */
sealed interface SandPitsCell {
    /** Unoccupied cell that grains may fall into. */
    data object Empty : SandPitsCell

    /** Impassable cell. Grains never enter or pass a wall. */
    data object Wall : SandPitsCell

    /** A colored grain resting in or moving through the field. [color] is a 1-based palette index. */
    data class Grain(val color: Int) : SandPitsCell {
        init {
            require(color > 0) { "grain color must be a positive palette index" }
        }
    }
}
