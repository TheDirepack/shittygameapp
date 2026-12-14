package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.AntArtGame
import com.thedirepack.shittygameapp.core.AntArtPhysicsMode
import com.thedirepack.shittygameapp.core.CellRemoval
import com.thedirepack.shittygameapp.core.GameSnapshot
import com.thedirepack.shittygameapp.core.GenerationConfig
import com.thedirepack.shittygameapp.core.GranularSandPhysics
import com.thedirepack.shittygameapp.core.LevelGenerator
import com.thedirepack.shittygameapp.core.LevelSpec
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.levelgen.FallingArtGenerator
import com.thedirepack.shittygameapp.levelgen.LevelSeeds
import com.thedirepack.shittygameapp.levelgen.MediaArtGenerator
import com.thedirepack.shittygameapp.levelgen.SymmetricArtGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val store = GameSnapshotStore(application)
    private val progressStore = HubProgressStore(application)
    private val mediaArtGenerator = MediaArtGenerator()
    private val strategies: List<LevelGenerator> = listOf(
        mediaArtGenerator,
        SymmetricArtGenerator(),
        FallingArtGenerator(),
    )
    private val strategyById: Map<String, LevelGenerator> = strategies.associateBy { it.id }
    private val granularPhysics = GranularSandPhysics()

    private var game: AntArtGame
    private var currentSpec: LevelSpec
    private var inBackground = true
    private var recentRemovals: List<CellRemoval> = emptyList()
    private var removalNonce: Long = 0L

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
        saveSnapshotAsync()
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
            saveSnapshotAsync()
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
            if (result.removals.isNotEmpty()) {
                recentRemovals = result.removals
                removalNonce++
            }
            publish()
            saveSnapshotAsync()
        }
    }

    fun restartLevel() {
        startLevel(currentSpec.generatorId, currentSpec.levelIndex)
    }

    fun nextLevel() {
        progressStore.recordWin(PlayableMode.ANT_ART.id, currentSpec.levelIndex)
        progressStore.saveCurrentLevel(PlayableMode.ANT_ART.id, currentSpec.levelIndex + 1)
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
        if (background) saveSnapshotAsync()
    }

    private fun startLevel(strategyId: String, levelIndex: Int) {
        val started = startFresh(strategyId, levelIndex)
        game = started.first
        currentSpec = started.second
        recentRemovals = emptyList()
        _uiState.value = buildUiState()
        saveSnapshotAsync()
    }

    private fun startFresh(strategyId: String, levelIndex: Int): Pair<AntArtGame, LevelSpec> {
        val generator = strategyById.getValue(strategyId)
        val seed = LevelSeeds.forLevel(BASE_SEED, levelIndex)
        val spec = generator.generate(seed, configFor(levelIndex))
        val physics = if (strategyId == "falling") granularPhysics else null
        return AntArtGame(
            levelSpec = spec,
            restoredState = null,
            physicsMode = AntArtPhysicsMode.PERIMETER_BOTTOM_UP,
            runtimePhysics = physics,
        ) to spec
    }

    private fun restoreGame(): Pair<AntArtGame, LevelSpec>? {
        val snapshot = store.load() ?: return null
        val generator = strategyById[snapshot.generatorId] ?: return null
        if (generator.version != snapshot.generatorVersion) return null
        // Upgrade legacy small-grid or single-lane saves into the crisp 24x24 setup.
        if (snapshot.state.target.width != GRID_SIZE || snapshot.state.target.height != GRID_SIZE) {
            return null
        }
        if (snapshot.state.queuedSources.size > 1 && snapshot.state.queuedSources.all { it.lane == 0 }) {
            return null
        }
        return runCatching {
            val spec = generator.generate(snapshot.seed, configFor(snapshot.levelIndex))
            val physics = if (snapshot.generatorId == "falling") granularPhysics else null
            AntArtGame(
                levelSpec = spec,
                restoredState = snapshot.state,
                physicsMode = AntArtPhysicsMode.PERIMETER_BOTTOM_UP,
                runtimePhysics = physics,
            ) to spec
        }.getOrNull()
    }

    private fun configFor(levelIndex: Int): GenerationConfig = GenerationConfig(
        levelIndex = levelIndex,
        width = GRID_SIZE,
        height = GRID_SIZE,
        colorCount = 4,
        maxQuota = 8,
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
            artName = if (currentSpec.generatorId == mediaArtGenerator.id) {
                mediaArtGenerator.artNameForSeed(currentSpec.seed)
            } else {
                null
            },
            recentRemovals = recentRemovals,
            removalNonce = removalNonce,
        )

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun saveSnapshotAsync() {
        val snap = GameSnapshot(
            generatorId = currentSpec.generatorId,
            generatorVersion = currentSpec.generatorVersion,
            seed = currentSpec.seed,
            levelIndex = currentSpec.levelIndex,
            state = game.state,
        )
        viewModelScope.launch(Dispatchers.IO) {
            store.save(snap)
        }
    }

    private fun strategyLabel(id: String): String = when (id) {
        "media-art" -> "Art Maps"
        "symmetric" -> "Symmetric"
        "falling" -> "Falling"
        else -> id
    }

    private companion object {
        const val BASE_SEED = 0x51EED5L
        const val DEFAULT_STRATEGY_ID = "media-art"
        const val AUTO_STEP_INTERVAL_MS = 75L
        const val SOURCE_LANES = 4
        const val GRID_SIZE = 16
    }
}
