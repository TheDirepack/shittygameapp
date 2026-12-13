package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunAction
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunArenaGenerator
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunChange
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunDirection
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunGenerator
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunMode
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class CollectRunUiState(
    val generatorId: String,
    val levelIndex: Int,
    val state: CollectRunState,
    val strategies: List<StrategyOption>,
) {
    val collectedCount: Int get() = state.pickups.count { it.collected }
    val totalPickups: Int get() = state.pickups.size
    val growthLevel: Int
        get() = 1 + state.growthThresholds.count { collectedCount >= it }
    val nextThreshold: Int?
        get() = state.growthThresholds.firstOrNull { collectedCount < it }
    val growthProgress: Float
        get() {
            val prev = state.growthThresholds.lastOrNull { collectedCount >= it } ?: 0
            val next = nextThreshold ?: return 1f
            return ((collectedCount - prev).toFloat() / (next - prev).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        }
    val absorbRadius: Double
        get() = state.baseAbsorbRadius + (growthLevel - 1) * state.radiusPerLevel + state.pickupRadius
    val bodyRadius: Double get() = CollectRunState.PLAYER_BODY_RADIUS
}

class CollectRunViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ModeSnapshotStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val mode = CollectRunMode()
    private val generators: List<ModeLevelGenerator<CollectRunState, CollectRunAction>> =
        listOf(CollectRunArenaGenerator(), CollectRunGenerator())
    private val generatorById = generators.associateBy { it.id }

    private var session: ModeSession<CollectRunState, CollectRunAction, CollectRunChange> =
        restoreOrStart()
    private var inBackground = true

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<CollectRunUiState> = _uiState.asStateFlow()

    init {
        saveSnapshot()
        viewModelScope.launch {
            var ticksSinceSave = 0
            while (isActive) {
                val intervalMs = if (session.level.generatorId == CollectRunArenaGenerator.GENERATOR_ID) {
                    ARENA_STEP_MS
                } else {
                    CLASSIC_STEP_MS
                }
                delay(intervalMs)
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

    fun setVectorIntent(dx: Double, dy: Double) {
        if (session.controller.state.outcome != Outcome.RUNNING) return
        val mag = StrictMath.hypot(dx, dy)
        val action = if (!mag.isFinite() || mag < DRAG_DEADZONE) {
            CollectRunAction.SetVectorIntent(0.0, 0.0)
        } else {
            val strength = (mag / MAX_JOYSTICK_DRAG).coerceIn(0.15, 1.0)
            var nx = (dx / mag) * strength
            var ny = (dy / mag) * strength
            val lenSq = nx * nx + ny * ny
            if (lenSq > 1.0) {
                val scale = 0.999999 / StrictMath.sqrt(lenSq)
                nx *= scale
                ny *= scale
            }
            CollectRunAction.SetVectorIntent(nx, ny)
        }
        if (session.controller.dispatch(action).accepted) {
            publish()
        }
    }

    fun setDirection(direction: CollectRunDirection) {
        if (session.controller.dispatch(CollectRunAction.SetIntent(direction)).accepted) {
            publish()
            saveSnapshot()
        }
    }

    fun selectStrategy(strategyId: String) {
        if (strategyId !in generatorById || strategyId == session.level.generatorId) return
        startLevel(strategyId, session.level.levelIndex)
    }

    fun restartLevel() {
        startLevel(session.level.generatorId, session.level.levelIndex)
    }

    fun nextLevel() {
        startLevel(session.level.generatorId, session.level.levelIndex + 1)
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
        if (background) saveSnapshot()
    }

    private fun startLevel(generatorId: String, levelIndex: Int) {
        val generator = generatorById.getValue(generatorId)
        session = factory.create(GameBinding(mode, generator), levelIndex)
        publish()
        saveSnapshot()
    }

    private fun restoreOrStart(): ModeSession<CollectRunState, CollectRunAction, CollectRunChange> {
        val snapshot = store.load(CollectRunMode.GAME_ID, CollectRunCodec)
        if (snapshot != null) {
            val generator = generatorById[snapshot.generatorId]
            if (generator != null) {
                runCatching {
                    return factory.create(
                        GameBinding(mode, generator),
                        snapshot.levelIndex,
                        restoredSnapshot = snapshot,
                    )
                }
            }
        }
        return factory.create(GameBinding(mode, generatorById.getValue(DEFAULT_STRATEGY_ID)), 0)
    }

    private fun buildUiState(): CollectRunUiState =
        CollectRunUiState(
            generatorId = session.level.generatorId,
            levelIndex = session.level.levelIndex,
            state = session.controller.state,
            strategies = generators.map { StrategyOption(it.id, strategyLabel(it.id)) },
        )

    private fun strategyLabel(id: String): String = when (id) {
        CollectRunArenaGenerator.GENERATOR_ID -> "Hole Arena"
        CollectRunGenerator.GAME_ID -> "Classic Grid"
        else -> id
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun saveSnapshot() {
        store.save(session.snapshot(), CollectRunCodec)
    }

    private companion object {
        const val BASE_SEED = 0x51EED5L
        const val DEFAULT_STRATEGY_ID = CollectRunArenaGenerator.GENERATOR_ID
        const val ARENA_STEP_MS = 16L
        const val CLASSIC_STEP_MS = 180L
        const val SAVE_EVERY_TICKS = 15
        const val DRAG_DEADZONE = 4.0
        const val MAX_JOYSTICK_DRAG = 110.0
    }
}
