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
)

/** Dedicated ViewModel for **Sandtrix** (endless fine-grained falling-sand tetrominoes). */
class SandtrixViewModel(application: Application) : AndroidViewModel(application) {
    private var runIndex = 0
    private var controller = createController(BASE_SEED)
    private var inBackground = true

    private val _uiState = MutableStateFlow(SandtrixUiState(runIndex, controller.state))
    val uiState: StateFlow<SandtrixUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(STEP_INTERVAL_MS)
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

    private fun createController(seed: Long): SandBlocksController =
        SandBlocksController(
            seed = seed,
            colorCount = 4,
            width = 100,
            height = 160,
            grainScale = 10,
        )

    private fun publish() {
        _uiState.value = SandtrixUiState(runIndex, controller.state)
    }

    private companion object {
        const val BASE_SEED = 0x5A4D7123L
        const val STEP_INTERVAL_MS = 16L
    }
}
