package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a scene_fix run. The scene definition ([tools], [regions],
 * [fixes]) is part of the state so a restored run is self-contained; the level
 * generator embeds it into [com.thedirepack.shittygameapp.core.GameLevel.initialState].
 *
 * Restore semantics: a restored state is used verbatim — its [outcome] is never
 * recomputed from scratch, so a WON/LOST snapshot stays terminal.
 *
 * [history] records every accepted change, oldest first. It is cleared by
 * [SceneFixAction.Reset], which returns the state to the level's initial state.
 */
data class SceneFixState(
    val templateId: String,
    val width: Int,
    val height: Int,
    val tools: List<SceneTool>,
    val regions: List<SceneRegion>,
    val fixes: List<FixSpec>,
    val maxMistakes: Int,
    val completedFixIds: List<String> = emptyList(),
    val smudges: List<SceneSmudge> = emptyList(),
    val mistakes: Int = 0,
    override val outcome: Outcome = Outcome.RUNNING,
    val history: List<SceneFixChange> = emptyList(),
) : ModeState {
    init {
        require(templateId.isNotBlank()) { "templateId must not be blank" }
        require(width in 1..64 && height in 1..64) { "scene dimensions out of range: ${width}x$height" }
        require(maxMistakes >= 1) { "maxMistakes must be at least 1, was $maxMistakes" }
        require(tools.isNotEmpty()) { "scene must offer at least one tool" }
        require(regions.isNotEmpty()) { "scene must define at least one region" }
        require(fixes.isNotEmpty()) { "scene must define at least one fix" }
        require(tools.map { it.id }.distinct().size == tools.size) { "duplicate tool ids" }
        require(regions.map { it.id }.distinct().size == regions.size) { "duplicate region ids" }
        require(fixes.map { it.id }.distinct().size == fixes.size) { "duplicate fix ids" }

        fun inBounds(cell: SceneCell) = cell.row in 0 until height && cell.col in 0 until width
        require(regions.all { region -> region.cells.all(::inBounds) }) { "region cells out of bounds" }
        require(fixes.all { fix -> fix.cells.all(::inBounds) }) { "fix target cells out of bounds" }

        val toolIds = tools.map { it.id }.toSet()
        val regionIds = regions.map { it.id }.toSet()
        require(fixes.all { it.toolId in toolIds }) { "fix references an unknown tool" }
        require(fixes.all { it.regionId in regionIds }) { "fix references an unknown region" }

        val fixIds = fixes.map { it.id }.toSet()
        require(completedFixIds.distinct().size == completedFixIds.size) { "completed fix ids must be distinct" }
        require(completedFixIds.all { it in fixIds }) { "completedFixIds references an unknown fix" }

        require(mistakes in 0..maxMistakes) { "mistakes $mistakes out of range 0..$maxMistakes" }
        require(smudges.size == mistakes) { "smudges (${smudges.size}) must match mistakes ($mistakes)" }
    }

    fun toolById(toolId: String): SceneTool? = tools.firstOrNull { it.id == toolId }

    fun regionById(regionId: String): SceneRegion? = regions.firstOrNull { it.id == regionId }

    fun isFixCompleted(fixId: String): Boolean = fixId in completedFixIds
}
