package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeAction
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeChange
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeMode
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ArrowEscapeUiState(
    val levelIndex: Int,
    val state: ArrowEscapeState,
    val blockedArrowId: String? = null,
    val blockedNonce: Long = 0L,
    val difficultyTier: DifficultyTier = DifficultyTier.EASY,
) {
    val outcome: Outcome get() = state.outcome
}

class ArrowEscapeViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(ArrowEscapeMode, ModeDifficultyEvaluators.rankedArrowEscapeGenerator())
    private var levelIndex: Int = progressStore.load(PlayableMode.ARROW_ESCAPE.id).currentLevel
    private var session: ModeSession<ArrowEscapeState, ArrowEscapeAction, ArrowEscapeChange> =
        factory.create(binding, levelIndex)
    private var blockedArrowId: String? = null
    private var blockedNonce: Long = 0L

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<ArrowEscapeUiState> = _uiState.asStateFlow()

    fun tapArrow(arrowId: String) {
        if (session.controller.state.outcome != Outcome.RUNNING) return
        val result = session.controller.dispatch(ArrowEscapeAction.Tap(arrowId))
        if (result.accepted) {
            blockedArrowId = null
            if (session.controller.state.outcome == Outcome.WON) {
                progressStore.recordWin(PlayableMode.ARROW_ESCAPE.id, levelIndex)
            }
        } else {
            blockedArrowId = arrowId
            blockedNonce++
        }
        publish()
    }

    fun resetLevel() {
        blockedArrowId = null
        session = factory.create(binding, levelIndex)
        publish()
    }

    fun nextLevel() {
        levelIndex += 1
        blockedArrowId = null
        progressStore.saveCurrentLevel(PlayableMode.ARROW_ESCAPE.id, levelIndex)
        session = factory.create(binding, levelIndex)
        publish()
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): ArrowEscapeUiState =
        ArrowEscapeUiState(
            levelIndex = levelIndex,
            state = session.controller.state,
            blockedArrowId = blockedArrowId,
            blockedNonce = blockedNonce,
            difficultyTier = ModeDifficultyEvaluators.arrowEscapeEvaluator.evaluate(session.level).tier,
        )

    private companion object {
        const val BASE_SEED = 70_300L
    }
}
