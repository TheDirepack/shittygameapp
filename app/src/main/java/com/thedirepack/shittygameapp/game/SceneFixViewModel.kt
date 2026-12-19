package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixAction
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixChange
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixMode
import com.thedirepack.shittygameapp.modes.scenefix.SceneFixState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SceneFixUiState(
    val levelIndex: Int,
    val state: SceneFixState,
    val selectedToolId: String?,
    val difficultyTier: DifficultyTier = DifficultyTier.EASY,
) {
    val outcome: Outcome get() = state.outcome

    /** Fixes completed so far. */
    val completedFixCount: Int get() = state.completedFixIds.size

    /** Fixes the scene requires in total. */
    val totalFixCount: Int get() = state.fixes.size

    /** Wrong applications recorded by the rules layer. */
    val mistakes: Int get() = state.mistakes

    /** Mistake budget for the current level. */
    val maxMistakes: Int get() = state.maxMistakes
}

/**
 * Fully discrete scene_fix host: selecting a tool and tapping a region are the only
 * inputs, so there is no tick loop and [com.thedirepack.shittygameapp.modes.scenefix.SceneFixController.step]
 * is never called. Taps only ever reach the rules layer through dispatch.
 */
class SceneFixViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(SceneFixMode(), ModeDifficultyEvaluators.rankedSceneFixGenerator())
    private var levelIndex: Int = progressStore.load(PlayableMode.SCENE_FIX.id).currentLevel
    private var session: ModeSession<SceneFixState, SceneFixAction, SceneFixChange> =
        factory.create(binding, levelIndex)
    private var selectedToolId: String? = session.controller.state.tools.firstOrNull()?.id

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<SceneFixUiState> = _uiState.asStateFlow()

    /** Selects a tool offered by the current scene; unknown ids are ignored. */
    fun selectTool(toolId: String) {
        if (session.controller.state.tools.any { it.id == toolId }) {
            selectedToolId = toolId
            publish()
        }
    }

    /**
     * Applies the selected tool to [regionId] through [SceneFixAction.ApplyTool]. No-op when
     * no tool is selected or the run is already terminal. A wrong application is an accepted
     * action (the controller records the mistake), so only rejections stay silent.
     */
    fun applyToolToRegion(regionId: String) {
        val toolId = selectedToolId ?: return
        if (session.controller.state.outcome != Outcome.RUNNING) return
        val result = session.controller.dispatch(SceneFixAction.ApplyTool(toolId, regionId))
        if (result.accepted) {
            if (session.controller.state.outcome == Outcome.WON) {
                progressStore.recordWin(PlayableMode.SCENE_FIX.id, levelIndex)
            }
            publish()
        }
    }

    /** Meta action: restores the level's pristine initial scene; accepted even when terminal. */
    fun resetLevel() {
        session.controller.dispatch(SceneFixAction.Reset)
        publish()
    }

    fun restartLevel() {
        session = factory.create(binding, levelIndex)
        publish()
    }

    fun nextLevel() {
        levelIndex += 1
        progressStore.saveCurrentLevel(PlayableMode.SCENE_FIX.id, levelIndex)
        session = factory.create(binding, levelIndex)
        publish()
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): SceneFixUiState {
        val st = session.controller.state
        // A fresh level may offer different tools (templates differ), so fall back to the
        // first offered tool whenever the selection no longer exists.
        val validSelection = if (st.tools.any { it.id == selectedToolId }) {
            selectedToolId
        } else {
            st.tools.firstOrNull()?.id
        }
        selectedToolId = validSelection
        return SceneFixUiState(
            levelIndex = levelIndex,
            state = st,
            selectedToolId = validSelection,
            difficultyTier = ModeDifficultyEvaluators.sceneFixEvaluator.evaluate(session.level).tier,
        )
    }

    private companion object {
        const val BASE_SEED = 74_900L
    }
}