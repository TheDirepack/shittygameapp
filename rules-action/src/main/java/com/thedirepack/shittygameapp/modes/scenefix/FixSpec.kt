package com.thedirepack.shittygameapp.modes.scenefix

enum class SceneFixKind {
    /** Fill the target cells with the matching pencil. */
    DRAW,

    /** Remove the stray marks occupying the target cells. */
    ERASE,

    /** Put the matching item into the slot described by the target cells. */
    PLACE,
}

/**
 * One required repair in the scene.
 *
 * Recognition: applying [toolId]'s tool to a region whose cells cover at least
 * [tolerance] of [cells] completes the fix. Any region may satisfy the fix;
 * [regionId] is the region the template was authored against and is used by the
 * witness. Alternate regions meeting the tolerance are accepted on purpose.
 *
 * [tolerance] is a fraction in the range (0.0, 1.0]; 1.0 demands full coverage.
 */
data class FixSpec(
    val id: String,
    val kind: SceneFixKind,
    val toolId: String,
    val regionId: String,
    val cells: Set<SceneCell>,
    val tolerance: Double,
) {
    init {
        require(id.isNotBlank()) { "fix id must not be blank" }
        require(toolId.isNotBlank()) { "fix '$id' toolId must not be blank" }
        require(regionId.isNotBlank()) { "fix '$id' regionId must not be blank" }
        require(cells.isNotEmpty()) { "fix '$id' target cells must not be empty" }
        require(tolerance > 0.0 && tolerance <= 1.0) { "fix '$id' tolerance must be in (0.0, 1.0], was $tolerance" }
    }
}
