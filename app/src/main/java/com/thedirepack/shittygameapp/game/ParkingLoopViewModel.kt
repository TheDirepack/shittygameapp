package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopAction
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopChange
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopMode
import com.thedirepack.shittygameapp.modes.parkingloop.ParkingLoopState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ParkingLoopUiState(
    val levelIndex: Int,
    val state: ParkingLoopState,
    val difficultyTier: DifficultyTier,
) {
    val outcome: Outcome get() = state.outcome
    val totalDemandRemaining: Int get() = state.ports.sumOf { it.remainingDemand }
    val canDispatch: Boolean
        get() = state.outcome == Outcome.RUNNING &&
            state.sourceQueue.isNotEmpty() &&
            state.freeEntrances().isNotEmpty()
}

class ParkingLoopViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(ParkingLoopMode(), ModeDifficultyEvaluators.rankedParkingLoopGenerator())

    private var levelIndex: Int = progressStore.load(PlayableMode.PARKING_LOOP.id).currentLevel
    private var session: ModeSession<ParkingLoopState, ParkingLoopAction, ParkingLoopChange> =
        factory.create(binding, levelIndex)
    private var winRecordedForLevel = false
    private var inBackground = true

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<ParkingLoopUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(TICK_MS)
                val st = session.controller.state
                if (!inBackground && st.outcome == Outcome.RUNNING && st.ring.any { it != null }) {
                    session.controller.step()
                    if (session.controller.state.outcome == Outcome.WON && !winRecordedForLevel) {
                        winRecordedForLevel = true
                        progressStore.recordWin(PlayableMode.PARKING_LOOP.id, levelIndex)
                    }
                    publish()
                }
            }
        }
    }

    fun dispatchHead(preferredSlot: Int? = null) {
        val st = session.controller.state
        if (st.outcome != Outcome.RUNNING) return
        val head = st.sourceQueue.firstOrNull() ?: return
        val free = st.freeEntrances()
        val slot = if (preferredSlot != null && preferredSlot in free) {
            preferredSlot
        } else {
            free.firstOrNull()
        } ?: return
        if (session.controller.dispatch(ParkingLoopAction.Dispatch(head.id, slot)).accepted) {
            publish()
        }
    }

    fun resetLevel() {
        winRecordedForLevel = false
        session = factory.create(binding, levelIndex)
        publish()
    }

    fun nextLevel() {
        levelIndex += 1
        winRecordedForLevel = false
        progressStore.saveCurrentLevel(PlayableMode.PARKING_LOOP.id, levelIndex)
        session = factory.create(binding, levelIndex)
        publish()
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): ParkingLoopUiState =
        ParkingLoopUiState(
            levelIndex = levelIndex,
            state = session.controller.state,
            difficultyTier = ModeDifficultyEvaluators.parkingLoopEvaluator.evaluate(session.level).tier,
        )

    private companion object {
        const val BASE_SEED = 100_600L
        const val TICK_MS = 380L
    }
}
