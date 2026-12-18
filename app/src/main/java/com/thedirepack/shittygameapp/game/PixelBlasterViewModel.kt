package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterAction
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterChange
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterMode
import com.thedirepack.shittygameapp.modes.pixelblaster.PixelBlasterState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PixelBlasterUiState(
    val levelIndex: Int,
    val state: PixelBlasterState,
    val autoRun: Boolean = false,
    val difficultyTier: DifficultyTier = DifficultyTier.EASY,
) {
    val outcome: Outcome get() = state.outcome
    val pixelsLeft: Int get() = state.target.pixels.count { it != null }
    val queuedCount: Int get() = state.queuedBlasters.size
    val beltOccupancy: Int get() = state.belt.count { it != null }
}

class PixelBlasterViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(PixelBlasterMode(), ModeDifficultyEvaluators.rankedPixelBlasterGenerator())
    private var levelIndex: Int = progressStore.load(PlayableMode.PIXEL_BLASTER.id).currentLevel
    private var session: ModeSession<PixelBlasterState, PixelBlasterAction, PixelBlasterChange> =
        factory.create(binding, levelIndex)
    private var autoRun = false
    private var inBackground = true

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<PixelBlasterUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(STEP_INTERVAL_MS)
                if (inBackground || !autoRun) continue
                if (session.controller.state.outcome != Outcome.RUNNING) continue
                session.controller.step()
                noteOutcome()
                publish()
            }
        }
    }

    /** Loads the first queued blaster onto the belt; a no-op once the run is terminal. */
    fun dispatchFirst() {
        if (session.controller.state.outcome != Outcome.RUNNING) return
        val first = session.controller.state.queuedBlasters.firstOrNull() ?: return
        val result = session.controller.dispatch(PixelBlasterAction.Dispatch(first.id))
        if (result.accepted) {
            noteOutcome()
            publish()
        }
    }

    fun stepOnce() {
        if (session.controller.state.outcome != Outcome.RUNNING) return
        session.controller.step()
        noteOutcome()
        publish()
    }

    fun toggleAutoRun() {
        if (session.controller.state.outcome != Outcome.RUNNING) return
        autoRun = !autoRun
        publish()
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
    }

    fun restartLevel() {
        autoRun = false
        session = factory.create(binding, levelIndex)
        publish()
    }

    fun nextLevel() {
        levelIndex += 1
        autoRun = false
        progressStore.saveCurrentLevel(PlayableMode.PIXEL_BLASTER.id, levelIndex)
        session = factory.create(binding, levelIndex)
        publish()
    }

    /** Records the win once and halts the auto loop as soon as the run reaches a terminal outcome. */
    private fun noteOutcome() {
        val outcome = session.controller.state.outcome
        if (outcome == Outcome.WON) {
            progressStore.recordWin(PlayableMode.PIXEL_BLASTER.id, levelIndex)
        }
        if (outcome != Outcome.RUNNING) {
            autoRun = false
        }
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): PixelBlasterUiState =
        PixelBlasterUiState(
            levelIndex = levelIndex,
            state = session.controller.state,
            autoRun = autoRun,
            difficultyTier = ModeDifficultyEvaluators.pixelBlasterEvaluator.evaluate(session.level).tier,
        )

    private companion object {
        const val BASE_SEED = 71_400L
        const val STEP_INTERVAL_MS = 350L
    }
}