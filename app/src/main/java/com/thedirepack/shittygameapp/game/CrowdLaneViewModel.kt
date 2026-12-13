package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.ModeSnapshot
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.levelgen.LevelSeeds
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaGenerator
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaMechanic
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class CrowdLaneUiState(
    val levelIndex: Int,
    val state: CrowdArenaState,
)

class CrowdLaneViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ModeSnapshotStore(application)

    private var levelIndex: Int
    private var seed: Long
    private var currentState: CrowdArenaState
    private var inBackground = true

    private val _uiState: MutableStateFlow<CrowdLaneUiState>
    val uiState: StateFlow<CrowdLaneUiState>

    init {
        val restored = store.load(STORAGE_ID, CrowdArenaCodec)
        if (restored != null && restored.rulesVersion == RULES_VERSION) {
            levelIndex = restored.levelIndex
            seed = restored.seed
            currentState = restored.state
        } else {
            levelIndex = 0
            seed = LevelSeeds.forLevel(BASE_SEED, 0)
            currentState = CrowdArenaGenerator.generate(seed, 0)
        }
        _uiState = MutableStateFlow(CrowdLaneUiState(levelIndex, currentState))
        uiState = _uiState.asStateFlow()
        saveSnapshot()

        viewModelScope.launch {
            var ticksSinceSave = 0
            while (isActive) {
                delay(STEP_INTERVAL_MS)
                if (!inBackground && currentState.outcome == Outcome.RUNNING) {
                    val next = CrowdArenaMechanic.step(currentState)
                    if (next != currentState) {
                        currentState = next
                        publish()
                        ticksSinceSave++
                        if (next.outcome != Outcome.RUNNING || ticksSinceSave >= SAVE_EVERY_TICKS) {
                            saveSnapshot()
                            ticksSinceSave = 0
                        }
                    }
                }
            }
        }
    }

    fun aimNormalized(x: Double) {
        val next = CrowdArenaMechanic.aim(currentState, x)
        if (next != currentState) {
            currentState = next
            publish()
        }
    }

    fun setFiring(firing: Boolean) {
        val next = CrowdArenaMechanic.setFiring(currentState, firing)
        if (next != currentState) {
            currentState = next
            publish()
            saveSnapshot()
        }
    }

    fun restartLevel() {
        startLevel(levelIndex)
    }

    fun nextLevel() {
        startLevel(levelIndex + 1)
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
        if (background) saveSnapshot()
    }

    private fun startLevel(index: Int) {
        levelIndex = index
        seed = LevelSeeds.forLevel(BASE_SEED, index)
        currentState = CrowdArenaGenerator.generate(seed, index)
        publish()
        saveSnapshot()
    }

    private fun publish() {
        _uiState.value = CrowdLaneUiState(levelIndex, currentState)
    }

    private fun saveSnapshot() {
        store.save(
            ModeSnapshot(
                gameId = STORAGE_ID,
                rulesVersion = RULES_VERSION,
                generatorId = STORAGE_ID,
                generatorVersion = 1,
                seed = seed,
                levelIndex = levelIndex,
                state = currentState,
            ),
            CrowdArenaCodec,
        )
    }

    private companion object {
        const val STORAGE_ID = "crowd_arena"
        const val RULES_VERSION = 1
        const val BASE_SEED = 0x51EED5L
        const val STEP_INTERVAL_MS = 16L
        const val SAVE_EVERY_TICKS = 15
    }
}
