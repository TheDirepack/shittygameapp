package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropAction
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropChange
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropGenerator
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropMode
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MergeDropUiState(
    val levelIndex: Int,
    val state: MergeDropState,
    val bestScore: Long,
    val moves: Int,
    val difficultyTier: DifficultyTier = DifficultyTier.EASY,
) {
    val maxTile: Int get() = state.board.items.maxOfOrNull { it.value } ?: 0
}

class MergeDropViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ModeSnapshotStore(application)
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)

    // Ranked + simulation-verified: every board is proven playable by the greedy
    // solver before the level is created, and its tier comes from simulated slack.
    private val binding = GameBinding(
        MergeDropMode(),
        ModeDifficultyEvaluators.rankedMergeDropGenerator(),
    )

    private var session: ModeSession<MergeDropState, MergeDropAction, MergeDropChange> =
        restoreOrStart()
    private var bestScore: Long = progressStore.load(PlayableMode.MERGE_DROP.id).bestScore
    private var moves: Int = 0

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<MergeDropUiState> = _uiState.asStateFlow()

    init {
        saveSnapshot()
    }

    fun slide(direction: DropDirection) {
        if (session.controller.dispatch(MergeDropAction.Slide(direction)).accepted) {
            moves++
            publish()
            saveSnapshot()
        }
    }

    fun undo() {
        if (session.controller.dispatch(MergeDropAction.Undo).accepted) {
            moves = (moves - 1).coerceAtLeast(0)
            publish()
            saveSnapshot()
        }
    }

    fun restartLevel() {
        moves = 0
        startLevel(session.level.levelIndex)
    }

    fun nextBoard() {
        moves = 0
        startLevel(session.level.levelIndex + 1)
    }

    private fun startLevel(levelIndex: Int) {
        session = factory.create(binding, levelIndex)
        publish()
        saveSnapshot()
    }

    private fun restoreOrStart(): ModeSession<MergeDropState, MergeDropAction, MergeDropChange> {
        val snapshot = store.load(MergeDropMode.GAME_ID, MergeDropCodec)
        if (snapshot != null) {
            runCatching {
                return factory.create(binding, snapshot.levelIndex, restoredSnapshot = snapshot)
            }
        }
        return factory.create(binding, 0)
    }

    private fun buildUiState(): MergeDropUiState {
        val st = session.controller.state
        val scoreLong = st.score.toLong()
        if (scoreLong > bestScore) {
            bestScore = progressStore.recordBestScore(PlayableMode.MERGE_DROP.id, scoreLong)
        }
        return MergeDropUiState(
            levelIndex = session.level.levelIndex,
            state = st,
            bestScore = bestScore,
            moves = moves,
            difficultyTier = ModeDifficultyEvaluators.mergeDropEvaluator.evaluate(session.level).tier,
        )
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun saveSnapshot() {
        store.save(session.snapshot(), MergeDropCodec)
    }

    private companion object {
        const val BASE_SEED = 0x51EED5L
    }
}
