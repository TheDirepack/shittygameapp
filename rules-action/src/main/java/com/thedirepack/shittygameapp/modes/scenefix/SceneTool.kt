package com.thedirepack.shittygameapp.modes.scenefix

enum class SceneToolKind {
    PENCIL,
    ERASER,
    PLACE_ITEM,
}

/**
 * A tool the player can apply to a region.
 *
 * [colorId] is set only for [SceneToolKind.PENCIL]; [itemId] only for [SceneToolKind.PLACE_ITEM].
 * Ids are stable strings (for example `pencil-yellow`, `eraser`, `place-star`).
 */
data class SceneTool(
    val id: String,
    val kind: SceneToolKind,
    val colorId: Int? = null,
    val itemId: String? = null,
) {
    init {
        require(id.isNotBlank()) { "tool id must not be blank" }
        when (kind) {
            SceneToolKind.PENCIL -> require(colorId != null && itemId == null) {
                "PENCIL requires a colorId and no itemId"
            }

            SceneToolKind.ERASER -> require(colorId == null && itemId == null) {
                "ERASER takes neither colorId nor itemId"
            }

            SceneToolKind.PLACE_ITEM -> require(itemId != null && colorId == null) {
                "PLACE_ITEM requires an itemId and no colorId"
            }
        }
    }
}
