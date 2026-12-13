package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.mechanics.drop.DropDirection
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropAction
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropChange
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropGenerator
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropMode
import com.thedirepack.shittygameapp.modes.mergedrop.MergeDropState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MergeDropUiState(
    val levelIndex: Int,
    val state: MergeDropState,
) {
    val maxTile: Int get() = state.board.items.maxOfOrNull { it.value } ?: 0
}

class MergeDropViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ModeSnapshotStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(MergeDropMode(), MergeDropGenerator())

    private var session: ModeSession<MergeDropState, MergeDropAction, MergeDropChange> =
        restoreOrStart()

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<MergeDropUiState> = _uiState.asStateFlow()

    init {
        saveSnapshot()
    }

    fun slide(direction: DropDirection) {
        if (session.controller.dispatch(MergeDropAction.Slide(direction)).accepted) {
            publish()
            saveSnapshot()
        }
    }

    fun undo() {
        if (session.controller.dispatch(MergeDropAction.Undo).accepted) {
            publish()
            saveSnapshot()
        }
    }

    fun restartLevel() {
        startLevel(session.level.levelIndex)
    }

    fun nextBoard() {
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

    private fun buildUiState(): MergeDropUiState =
        MergeDropUiState(
            levelIndex = session.level.levelIndex,
            state = session.controller.state,
        )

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
