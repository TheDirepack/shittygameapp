package com.thedirepack.shittygameapp.game

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitAction
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitChange
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitGenerator
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitMode
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitState
import com.thedirepack.shittygameapp.modes.blockexit.Direction
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BlockExitUiState(
    val levelIndex: Int,
    val state: BlockExitState,
    val canUndo: Boolean,
) {
    val outcome: Outcome get() = state.outcome
}

class BlockExitViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(BlockExitMode(), BlockExitGenerator())
    private var levelIndex: Int = prefs.getInt(KEY_LEVEL, 0).coerceAtLeast(0)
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
        levelIndex += 1
        prefs.edit().putInt(KEY_LEVEL, levelIndex).apply()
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
        )
    }

    companion object {
        const val PREFS_NAME = "block_exit_progress"
        const val KEY_LEVEL = "level_index"
        private const val BASE_SEED = 60_200L
    }
}
