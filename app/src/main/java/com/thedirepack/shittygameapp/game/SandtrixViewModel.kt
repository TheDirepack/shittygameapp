package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.sandblocks.SandBlocksController
import com.thedirepack.shittygameapp.modes.sandblocks.SandBlocksState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SandtrixUiState(
    val runIndex: Int,
    val state: SandBlocksState,
    val bestScore: Long,
    val speedLevel: Int,
)

/** Dedicated ViewModel for **Sandtrix** (endless fine-grained falling-sand tetrominoes). */
class SandtrixViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private var runIndex = 0
    private var bestScore = progressStore.load(PlayableMode.SANDTRIX.id).bestScore
    private var controller = createController(BASE_SEED)
    private var inBackground = true

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<SandtrixUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                val speedLevel = currentSpeedLevel()
                val stepMs = (BASE_STEP_MS - (speedLevel - 1) * 1L).coerceAtLeast(MIN_STEP_MS)
                delay(stepMs)
                if (!inBackground && controller.state.outcome == Outcome.RUNNING) {
                    controller.step()
                    publish()
                }
            }
        }
    }

    fun moveLeft() {
        controller.moveHorizontal(-1)
        publish()
    }

    fun moveRight() {
        controller.moveHorizontal(1)
        publish()
    }

    fun rotate() {
        controller.rotate()
        publish()
    }

    fun hardDrop() {
        controller.hardDrop()
        publish()
    }

    fun restartRun() {
        runIndex++
        controller = createController(BASE_SEED + runIndex * 0x9E3779B9L)
        publish()
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
        if (background) controller.setSoftDrop(false)
    }

    private fun currentSpeedLevel(): Int = 1 + (controller.state.linesCleared / 4)

    private fun createController(seed: Long): SandBlocksController =
        SandBlocksController(
            seed = seed,
            colorCount = 4,
            width = 100,
            height = 160,
            grainScale = 10,
        )

    private fun buildUiState(): SandtrixUiState {
        val st = controller.state
        val scoreLong = st.score.toLong()
        if (scoreLong > bestScore) {
            bestScore = progressStore.recordBestScore(PlayableMode.SANDTRIX.id, scoreLong)
        }
        return SandtrixUiState(
            runIndex = runIndex,
            state = st,
            bestScore = bestScore,
            speedLevel = currentSpeedLevel(),
        )
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private companion object {
        const val BASE_SEED = 0x5A4D7123L
        const val BASE_STEP_MS = 18L
        const val MIN_STEP_MS = 9L
    }
}
