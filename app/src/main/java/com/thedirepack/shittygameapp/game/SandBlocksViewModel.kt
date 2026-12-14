package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.sandblocks.SandDropPuzzleController
import com.thedirepack.shittygameapp.modes.sandblocks.SandDropPuzzleState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SandBlocksUiState(
    val levelIndex: Int,
    val dropState: SandDropPuzzleState,
)

/** ViewModel for Rollic-style **Sand Blocks** (2D sliding-tray + multi-tank drop puzzle). */
class SandBlocksViewModel(application: Application) : AndroidViewModel(application) {
    private var levelIndex = 0
    private var dropController = SandDropPuzzleController(seed = BASE_SEED, levelIndex = 0)
    private var inBackground = true

    private val _uiState = MutableStateFlow(SandBlocksUiState(levelIndex, dropController.state))
    val uiState: StateFlow<SandBlocksUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(STEP_INTERVAL_MS)
                if (!inBackground && dropController.state.outcome == Outcome.RUNNING) {
                    dropController.step()
                    publish()
                }
            }
        }
    }

    fun selectTray(trayId: String?) {
        dropController.selectTray(trayId)
        publish()
    }

    fun dragTrayToward(trayId: String, targetCol: Int, targetRow: Int) {
        dropController.dragTrayToward(trayId, targetCol, targetRow)
        publish()
    }

    fun restartLevel() {
        dropController = SandDropPuzzleController(seed = BASE_SEED, levelIndex = levelIndex)
        publish()
    }

    fun nextLevel() {
        levelIndex++
        dropController = SandDropPuzzleController(seed = BASE_SEED, levelIndex = levelIndex)
        publish()
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
    }

    private fun publish() {
        _uiState.value = SandBlocksUiState(levelIndex, dropController.state)
    }

    private companion object {
        const val BASE_SEED = 0x5A4DB10CL
        const val STEP_INTERVAL_MS = 16L
    }
}
