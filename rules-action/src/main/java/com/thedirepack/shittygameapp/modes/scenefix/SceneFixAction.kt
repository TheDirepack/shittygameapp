package com.thedirepack.shittygameapp.modes.scenefix

/** Domain intents for scene_fix. Screen coordinates never appear here; regions are addressed by id. */
sealed interface SceneFixAction {

    /** Apply [toolId] to [regionId]. */
    data class ApplyTool(val toolId: String, val regionId: String) : SceneFixAction {
        init {
            require(toolId.isNotBlank()) { "toolId must not be blank" }
            require(regionId.isNotBlank()) { "regionId must not be blank" }
        }
    }

    /**
     * Discard all progress and return to the pristine initial scene.
     *
     * Reset is a meta action, not a gameplay action: it is accepted even from a
     * terminal state and restores [com.thedirepack.shittygameapp.core.GameLevel.initialState] exactly.
     */
    data object Reset : SceneFixAction
}
