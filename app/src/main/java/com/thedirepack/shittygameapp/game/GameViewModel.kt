package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.GameSnapshot
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.LevelSpec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.levelgen.FallingArtGenerator
import com.thedirepack.shittygameapp.levelgen.LevelSeeds
import com.thedirepack.shittygameapp.levelgen.SymmetricArtGenerator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val store = GameSnapshotStore(application)
    private val strategies: List<LevelGenerator> = listOf(SymmetricArtGenerator(), FallingArtGenerator())
    private val strategyById: Map<String, LevelGenerator> = strategies.associateBy { it.id }

    private var game: AntArtGame
    private var currentSpec: LevelSpec
    private var inBackground = true

    private val _uiState: MutableStateFlow<GameUiState>
    val uiState: StateFlow<GameUiState>

    init {
        val restored = restoreGame()
        if (restored != null) {
            game = restored.first
            currentSpec = restored.second
        } else {
            val started = startFresh(DEFAULT_STRATEGY_ID, levelIndex = 0)
            game = started.first
            currentSpec = started.second
        }
        _uiState = MutableStateFlow(buildUiState())
        uiState = _uiState.asStateFlow()
        saveSnapshot()
        viewModelScope.launch {
            while (isActive) {
                delay(AUTO_STEP_INTERVAL_MS)
                val state = _uiState.value
                if (!inBackground &&
                    state.outcome == Outcome.RUNNING &&
                    state.activeJobs.isNotEmpty()
                ) {
                    step()
                }
            }
        }
    }

    fun dispatchSource(sourceId: String) {
        val result = game.dispatch(sourceId)
        if (result.accepted) {
            publish()
            saveSnapshot()
        }
    }

    fun dispatchFrontSource() {
        val front = game.state.queuedSources.firstOrNull() ?: return
        dispatchSource(front.id)
    }

    fun step() {
        if (game.state.outcome != Outcome.RUNNING) return
        val result = game.step()
        if (result.removals.isNotEmpty() || result.state.outcome != _uiState.value.outcome) {
            publish()
            saveSnapshot()
        }
    }

    fun restartLevel() {
        startLevel(currentSpec.generatorId, currentSpec.levelIndex)
    }

    fun nextLevel() {
        startLevel(currentSpec.generatorId, currentSpec.levelIndex + 1)
    }

    fun selectStrategy(strategyId: String) {
        if (strategyById.containsKey(strategyId) && strategyId != currentSpec.generatorId) {
            startLevel(strategyId, currentSpec.levelIndex)
        }
    }

    /** Lifecycle hook: pauses auto-stepping and persists while the app is not visible. */
    fun setInBackground(background: Boolean) {
        inBackground = background
        if (background) saveSnapshot()
    }

    private fun startLevel(strategyId: String, levelIndex: Int) {
        val started = startFresh(strategyId, levelIndex)
        game = started.first
        currentSpec = started.second
        _uiState.value = buildUiState()
        saveSnapshot()
    }

    private fun startFresh(strategyId: String, levelIndex: Int): Pair<AntArtGame, LevelSpec> {
        val generator = strategyById.getValue(strategyId)
        val seed = LevelSeeds.forLevel(BASE_SEED, levelIndex)
        val spec = generator.generate(seed, configFor(levelIndex))
        return AntArtGame(spec) to spec
    }

    private fun restoreGame(): Pair<AntArtGame, LevelSpec>? {
        val snapshot = store.load() ?: return null
        val generator = strategyById[snapshot.generatorId] ?: return null
        if (generator.version != snapshot.generatorVersion) return null
        // Upgrade legacy single-lane saves cleanly into a fresh multi-column grid.
        if (snapshot.state.queuedSources.size > 1 && snapshot.state.queuedSources.all { it.lane == 0 }) {
            return null
        }
        return runCatching {
            val spec = generator.generate(snapshot.seed, configFor(snapshot.levelIndex))
            AntArtGame(spec, snapshot.state) to spec
        }.getOrNull()
    }

    private fun configFor(levelIndex: Int): GenerationConfig = GenerationConfig(
        levelIndex = levelIndex,
        width = 9,
        height = 9,
        colorCount = 4,
        maxQuota = 5,
        activeSlots = 5,
        sourceLanes = SOURCE_LANES,
    )

    private fun buildUiState(): GameUiState =
        GameUiState(
            generatorId = currentSpec.generatorId,
            levelIndex = currentSpec.levelIndex,
            target = game.state.target,
            queuedSources = game.state.queuedSources,
            activeJobs = game.state.activeJobs,
            maxActiveSlots = game.state.maxActiveSlots,
            outcome = game.state.outcome,
            autoStep = true,
            strategies = strategies.map { StrategyOption(it.id, strategyLabel(it.id)) },
        )

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun saveSnapshot() {
        val state = game.state
        store.save(
            GameSnapshot(
                generatorId = currentSpec.generatorId,
                generatorVersion = currentSpec.generatorVersion,
                seed = currentSpec.seed,
                levelIndex = currentSpec.levelIndex,
                state = state,
            ),
        )
    }

    private fun strategyLabel(id: String): String = when (id) {
        "symmetric" -> "Symmetric"
        "falling" -> "Falling"
        else -> id
    }

    private companion object {
        const val BASE_SEED = 0x51EED5L
        const val DEFAULT_STRATEGY_ID = "symmetric"
        const val AUTO_STEP_INTERVAL_MS = 180L
        const val SOURCE_LANES = 4
    }
}
