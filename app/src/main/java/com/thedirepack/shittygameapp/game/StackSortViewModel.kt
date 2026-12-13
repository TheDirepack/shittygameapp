package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.stacksort.StackSortAction
import com.thedirepack.shittygameapp.modes.stacksort.StackSortChange
import com.thedirepack.shittygameapp.modes.stacksort.StackSortGenerator
import com.thedirepack.shittygameapp.modes.stacksort.StackSortMode
import com.thedirepack.shittygameapp.modes.stacksort.StackSortState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StackSortUiState(
    val levelIndex: Int,
    val state: StackSortState,
    val selectedStackIndex: Int?,
)

class StackSortViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ModeSnapshotStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(StackSortMode, StackSortGenerator())

    private var session: ModeSession<StackSortState, StackSortAction, StackSortChange> =
        restoreOrStart()
    private var selectedIndex: Int? = null

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<StackSortUiState> = _uiState.asStateFlow()

    init {
        saveSnapshot()
    }

    fun tapStack(index: Int) {
        val current = session.controller.state
        if (current.outcome != Outcome.RUNNING || index !in current.stacks.indices) return
        val selected = selectedIndex
        if (selected == null) {
            if (current.stacks[index].isNotEmpty()) {
                selectedIndex = index
                publish()
            }
            return
        }
        if (selected == index) {
            selectedIndex = null
            publish()
            return
        }
        val result = session.controller.dispatch(StackSortAction.Transfer(selected, index))
        selectedIndex = null
        publish()
        if (result.accepted) {
            saveSnapshot()
        }
    }

    fun undo() {
        if (session.controller.dispatch(StackSortAction.Undo).accepted) {
            selectedIndex = null
            publish()
            saveSnapshot()
        }
    }

    fun restartLevel() {
        startLevel(session.level.levelIndex)
    }

    fun nextLevel() {
        startLevel(session.level.levelIndex + 1)
    }

    private fun startLevel(levelIndex: Int) {
        session = factory.create(binding, levelIndex)
        selectedIndex = null
        publish()
        saveSnapshot()
    }

    private fun restoreOrStart(): ModeSession<StackSortState, StackSortAction, StackSortChange> {
        val snapshot = store.load(StackSortMode.ID, StackSortCodec)
        if (snapshot != null) {
            runCatching {
                return factory.create(binding, snapshot.levelIndex, restoredSnapshot = snapshot)
            }
        }
        return factory.create(binding, 0)
    }

    private fun buildUiState(): StackSortUiState =
        StackSortUiState(
            levelIndex = session.level.levelIndex,
            state = session.controller.state,
            selectedStackIndex = selectedIndex,
        )

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun saveSnapshot() {
        store.save(session.snapshot(), StackSortCodec)
    }

    private companion object {
        const val BASE_SEED = 0x51EED5L
    }
}
