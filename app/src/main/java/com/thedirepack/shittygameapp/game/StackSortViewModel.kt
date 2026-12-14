package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.stacksort.StackSortAction
import com.thedirepack.shittygameapp.modes.stacksort.StackSortChallengeGenerator
import com.thedirepack.shittygameapp.modes.stacksort.StackSortChange
import com.thedirepack.shittygameapp.modes.stacksort.StackSortMode
import com.thedirepack.shittygameapp.modes.stacksort.StackSortState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StackPourEvent(
    val fromIndex: Int,
    val toIndex: Int,
    val colorId: Int,
    val nonce: Long,
)

data class StackSortUiState(
    val levelIndex: Int,
    val state: StackSortState,
    val selectedStackIndex: Int?,
    val lastPour: StackPourEvent? = null,
)

class StackSortViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ModeSnapshotStore(application)
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(StackSortMode, StackSortChallengeGenerator())

    private var session: ModeSession<StackSortState, StackSortAction, StackSortChange> =
        restoreOrStart()
    private var selectedIndex: Int? = null
    private var lastPour: StackPourEvent? = null
    private var pourNonce: Long = 0L

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<StackSortUiState> = _uiState.asStateFlow()

    init {
        saveSnapshotAsync()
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
        val pouredColor = current.stacks[selected].lastOrNull()
        val result = session.controller.dispatch(StackSortAction.Transfer(selected, index))
        selectedIndex = null
        if (result.accepted && pouredColor != null) {
            pourNonce++
            lastPour = StackPourEvent(
                fromIndex = selected,
                toIndex = index,
                colorId = pouredColor,
                nonce = pourNonce,
            )
            publish()
            saveSnapshotAsync()
        } else {
            publish()
        }
    }

    fun undo() {
        if (session.controller.dispatch(StackSortAction.Undo).accepted) {
            selectedIndex = null
            lastPour = null
            publish()
            saveSnapshotAsync()
        }
    }

    fun restartLevel() {
        startLevel(session.level.levelIndex)
    }

    fun nextLevel() {
        val currentLevel = session.level.levelIndex
        progressStore.recordWin(PlayableMode.STACK_SORT.id, currentLevel)
        progressStore.saveCurrentLevel(PlayableMode.STACK_SORT.id, currentLevel + 1)
        startLevel(currentLevel + 1)
    }

    private fun startLevel(levelIndex: Int) {
        session = factory.create(binding, levelIndex)
        selectedIndex = null
        lastPour = null
        publish()
        saveSnapshotAsync()
    }

    private fun restoreOrStart(): ModeSession<StackSortState, StackSortAction, StackSortChange> {
        val snapshot = store.load(StackSortMode.ID, StackSortCodec)
        if (snapshot != null && snapshot.generatorId == binding.generator.id) {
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
            lastPour = lastPour,
        )

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun saveSnapshotAsync() {
        val snap = session.snapshot()
        viewModelScope.launch(Dispatchers.IO) {
            store.save(snap, StackSortCodec)
        }
    }

    private companion object {
        const val BASE_SEED = 0x51EED5L
    }
}
