package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitAction
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitChange
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitMode
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitState
import com.thedirepack.shittygameapp.modes.blockexit.Direction
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BlockExitUiState(
    val levelIndex: Int,
    val state: BlockExitState,
    val canUndo: Boolean,
    val difficultyTier: DifficultyTier,
) {
    val outcome: Outcome get() = state.outcome
}

class BlockExitViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(BlockExitMode(), ModeDifficultyEvaluators.rankedBlockExitGenerator())
    private var levelIndex: Int = progressStore.load(PlayableMode.BLOCK_EXIT.id).currentLevel
    private var session: ModeSession<BlockExitState, BlockExitAction, BlockExitChange> =
        factory.create(binding, levelIndex)

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<BlockExitUiState> = _uiState.asStateFlow()

    fun slide(pieceId: String, direction: Direction, distance: Int = 1): Boolean {
        if (session.controller.state.outcome != Outcome.RUNNING) return false
        val accepted = session.controller.dispatch(BlockExitAction.Slide(pieceId, direction, distance)).accepted
        if (accepted) {
            publish()
        }
        return accepted
    }

    fun undo() {
        if (session.controller.dispatch(BlockExitAction.Undo).accepted) {
            publish()
        }
    }

    fun resetLevel() {
        session = factory.create(binding, levelIndex)
        publish()
    }

    fun nextLevel() {
        progressStore.recordWin(PlayableMode.BLOCK_EXIT.id, levelIndex)
        levelIndex += 1
        progressStore.saveCurrentLevel(PlayableMode.BLOCK_EXIT.id, levelIndex)
        session = factory.create(binding, levelIndex)
        publish()
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): BlockExitUiState {
        val st = session.controller.state
        return BlockExitUiState(
            levelIndex = levelIndex,
            state = st,
            canUndo = st.undoStack.isNotEmpty() && st.outcome == Outcome.RUNNING,
            difficultyTier = ModeDifficultyEvaluators.blockExitEvaluator.evaluate(session.level).tier,
        )
    }

    private companion object {
        const val BASE_SEED = 60_200L
    }
}
