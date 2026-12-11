package com.thedirepack.shittygameapp.modes.scenefix

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * Entry point for the `scene_fix` mode. [rulesVersion] is 1.
 *
 * [create] with a non-null [restoredState] returns a controller driven by that state
 * verbatim (including a terminal outcome); it never recomputes the outcome.
 */
class SceneFixMode : GameMode<SceneFixState, SceneFixAction, SceneFixChange> {
    override val id: String = "scene_fix"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<SceneFixState, SceneFixAction>,
        restoredState: SceneFixState?,
    ): GameController<SceneFixState, SceneFixAction, SceneFixChange> =
        SceneFixController(level, restoredState)
}
