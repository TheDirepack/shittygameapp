package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortAction
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortChange
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortMode
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class CargoSortUiState(
    val levelIndex: Int,
    val state: CargoSortState,
    val autoRun: Boolean = false,
    val difficultyTier: DifficultyTier = DifficultyTier.EASY,
) {
    val outcome: Outcome get() = state.outcome

    /** Total receiver demand not yet delivered across all receivers. */
    val demandLeft: Int get() = state.receivers.sumOf { it.demand - it.delivered }

    /** Total boxes still waiting in source queues, across all sources. */
    val queuedBoxes: Int get() = state.sources.sumOf { it.queue.size }
}

class CargoSortViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(CargoSortMode(), ModeDifficultyEvaluators.rankedCargoSortGenerator())
    private var levelIndex: Int = progressStore.load(PlayableMode.CARGO_SORT.id).currentLevel
    private var session: ModeSession<CargoSortState, CargoSortAction, CargoSortChange> =
        factory.create(binding, levelIndex)
    private var autoRun = false
    private var inBackground = true

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<CargoSortUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(TICK_MS)
                if (inBackground || !autoRun) continue
                if (session.controller.state.outcome != Outcome.RUNNING) continue
                session.controller.step()
                noteOutcome()
                publish()
            }
        }
    }

    /** Releases the next bounded batch from [sourceId]; a no-op once the run is terminal. */
    fun release(sourceId: String) {
        if (session.controller.state.outcome != Outcome.RUNNING) return
        val result = session.controller.dispatch(CargoSortAction.Release(sourceId))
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
        progressStore.saveCurrentLevel(PlayableMode.CARGO_SORT.id, levelIndex)
        session = factory.create(binding, levelIndex)
        publish()
    }

    /** Records the win once and halts the auto loop as soon as the run reaches a terminal outcome. */
    private fun noteOutcome() {
        val outcome = session.controller.state.outcome
        if (outcome == Outcome.WON) {
            progressStore.recordWin(PlayableMode.CARGO_SORT.id, levelIndex)
        }
        if (outcome != Outcome.RUNNING) {
            autoRun = false
        }
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): CargoSortUiState =
        CargoSortUiState(
            levelIndex = levelIndex,
            state = session.controller.state,
            autoRun = autoRun,
            difficultyTier = ModeDifficultyEvaluators.cargoSortEvaluator.evaluate(session.level).tier,
        )

    private companion object {
        const val BASE_SEED = 72_500L
        const val TICK_MS = 380L
    }
}