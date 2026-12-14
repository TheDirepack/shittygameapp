package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.sandblocks.SandBlocksController
import com.thedirepack.shittygameapp.modes.sandblocks.SandBlocksState
import com.thedirepack.shittygameapp.modes.sandblocks.SandDropPuzzleController
import com.thedirepack.shittygameapp.modes.sandblocks.SandDropPuzzleState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class SandSubMode {
    DROP_PUZZLE,
    ENDLESS_SAND,
}

data class SandBlocksUiState(
    val subMode: SandSubMode,
    val levelIndex: Int,
    val dropState: SandDropPuzzleState,
    val endlessState: SandBlocksState,
)

class SandBlocksViewModel(application: Application) : AndroidViewModel(application) {
    private var subMode = SandSubMode.DROP_PUZZLE
    private var levelIndex = 0
    private var dropController = SandDropPuzzleController(seed = BASE_SEED, levelIndex = 0)
    private var endlessController = createFineEndless(BASE_SEED)
    private var inBackground = true

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<SandBlocksUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(STEP_INTERVAL_MS)
                if (!inBackground) {
                    when (subMode) {
                        SandSubMode.DROP_PUZZLE -> {
                            if (dropController.state.outcome == Outcome.RUNNING) {
                                dropController.step()
                                publish()
                            }
                        }
                        SandSubMode.ENDLESS_SAND -> {
                            if (endlessController.state.outcome == Outcome.RUNNING) {
                                endlessController.step()
                                publish()
                            }
                        }
                    }
                }
            }
        }
    }

    fun selectSubMode(mode: SandSubMode) {
        if (subMode != mode) {
            subMode = mode
            publish()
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

    fun moveLeft() {
        endlessController.moveHorizontal(-1)
        publish()
    }

    fun moveRight() {
        endlessController.moveHorizontal(1)
        publish()
    }

    fun rotate() {
        endlessController.rotate()
        publish()
    }

    fun hardDrop() {
        endlessController.hardDrop()
        publish()
    }

    fun restartLevel() {
        when (subMode) {
            SandSubMode.DROP_PUZZLE -> {
                dropController = SandDropPuzzleController(seed = BASE_SEED, levelIndex = levelIndex)
            }
            SandSubMode.ENDLESS_SAND -> {
                endlessController = createFineEndless(BASE_SEED + levelIndex * 0x9E3779B9L + 17L)
            }
        }
        publish()
    }

    fun nextLevel() {
        levelIndex++
        dropController = SandDropPuzzleController(seed = BASE_SEED, levelIndex = levelIndex)
        endlessController = createFineEndless(BASE_SEED + levelIndex * 0x9E3779B9L)
        publish()
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
        if (background) {
            endlessController.setSoftDrop(false)
        }
    }

    private fun createFineEndless(seed: Long): SandBlocksController =
        SandBlocksController(
            seed = seed,
            colorCount = 4,
            width = 100,
            height = 160,
            grainScale = 10,
        )

    private fun buildUiState(): SandBlocksUiState =
        SandBlocksUiState(
            subMode = subMode,
            levelIndex = levelIndex,
            dropState = dropController.state,
            endlessState = endlessController.state,
        )

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private companion object {
        const val BASE_SEED = 0x5A4DB10CL
        const val STEP_INTERVAL_MS = 16L
    }
}
