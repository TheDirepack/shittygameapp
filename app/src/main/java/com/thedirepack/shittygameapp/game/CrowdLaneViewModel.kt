package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneAction
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneChange
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneGenerator
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneMode
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdLaneModeState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class CrowdLaneUiState(
    val levelIndex: Int,
    val state: CrowdLaneModeState,
)

class CrowdLaneViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ModeSnapshotStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val mode = CrowdLaneMode()
    private val binding = GameBinding(mode, CrowdLaneGenerator())

    private var session: ModeSession<CrowdLaneModeState, CrowdLaneAction, CrowdLaneChange> =
        restoreOrStart()
    private var inBackground = true

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<CrowdLaneUiState> = _uiState.asStateFlow()

    init {
        saveSnapshot()
        viewModelScope.launch {
            var ticksSinceSave = 0
            while (isActive) {
                delay(STEP_INTERVAL_MS)
                if (!inBackground && session.controller.state.outcome == Outcome.RUNNING) {
                    session.controller.step()
                    publish()
                    ticksSinceSave++
                    if (session.controller.state.outcome != Outcome.RUNNING || ticksSinceSave >= SAVE_EVERY_TICKS) {
                        saveSnapshot()
                        ticksSinceSave = 0
                    }
                }
            }
        }
    }

    fun aim(lane: Int) {
        if (session.controller.dispatch(CrowdLaneAction.Aim(lane)).accepted) {
            publish()
            saveSnapshot()
        }
    }

    fun setFiring(firing: Boolean) {
        if (session.controller.dispatch(CrowdLaneAction.SetFiring(firing)).accepted) {
            publish()
            saveSnapshot()
        }
    }

    fun toggleFiring() {
        setFiring(!session.controller.state.crowd.firing)
    }

    fun restartLevel() {
        startLevel(session.level.levelIndex)
    }

    fun nextLevel() {
        startLevel(session.level.levelIndex + 1)
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
        if (background) saveSnapshot()
    }

    private fun startLevel(levelIndex: Int) {
        session = factory.create(binding, levelIndex)
        publish()
        saveSnapshot()
    }

    private fun restoreOrStart(): ModeSession<CrowdLaneModeState, CrowdLaneAction, CrowdLaneChange> {
        val snapshot = store.load(mode.id, CrowdLaneCodec)
        if (snapshot != null) {
            runCatching {
                return factory.create(binding, snapshot.levelIndex, restoredSnapshot = snapshot)
            }
        }
        return factory.create(binding, 0)
    }

    private fun buildUiState(): CrowdLaneUiState =
        CrowdLaneUiState(
            levelIndex = session.level.levelIndex,
            state = session.controller.state,
        )

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun saveSnapshot() {
        store.save(session.snapshot(), CrowdLaneCodec)
    }

    private companion object {
        const val BASE_SEED = 0x51EED5L
        const val STEP_INTERVAL_MS = 220L
        const val SAVE_EVERY_TICKS = 3
    }
}
