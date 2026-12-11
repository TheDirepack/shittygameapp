package com.thedirepack.shittygameapp.modes.scenefix

/**
 * A named, non-empty set of cells the player may address with an action.
 * [shape] is a display hint for UI (`rect`, `ellipse`, `plus`, `custom`); recognition
 * only ever uses [cells].
 */
data class SceneRegion(
    val id: String,
    val label: String,
    val shape: String,
    val cells: Set<SceneCell>,
) {
    init {
        require(id.isNotBlank()) { "region id must not be blank" }
        require(label.isNotBlank()) { "region label must not be blank" }
        require(shape.isNotBlank()) { "region shape must not be blank" }
        require(cells.isNotEmpty()) { "region '$id' must contain at least one cell" }
    }
}
