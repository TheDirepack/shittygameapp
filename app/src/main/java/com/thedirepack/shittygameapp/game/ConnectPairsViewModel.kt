package com.thedirepack.shittygameapp.game

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsAction
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsChange
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsGenerator
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsMode
import com.thedirepack.shittygameapp.modes.connectpairs.ConnectPairsState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ConnectPairsUiState(
    val levelIndex: Int,
    val state: ConnectPairsState,
    val completedPairs: Int,
    val coveragePercent: Int,
) {
    val outcome: Outcome get() = state.outcome
}

class ConnectPairsViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(ConnectPairsMode(), ConnectPairsGenerator())
    private var levelIndex: Int = prefs.getInt(KEY_LEVEL, 0).coerceAtLeast(0)
    private var session: ModeSession<ConnectPairsState, ConnectPairsAction, ConnectPairsChange> =
        factory.create(binding, levelIndex)

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<ConnectPairsUiState> = _uiState.asStateFlow()

    fun startPath(pairId: Int, startCell: Int) {
        val current = session.controller.state
        if (current.outcome != Outcome.RUNNING) return
        if (current.paths.containsKey(pairId)) {
            session.controller.dispatch(ConnectPairsAction.Erase(pairId))
        }
        session.controller.dispatch(ConnectPairsAction.Draw(pairId, startCell))
        publish()
    }

    fun dragOverCell(pairId: Int, cell: Int) {
        val current = session.controller.state
        if (current.outcome != Outcome.RUNNING) return
        val path = current.paths[pairId]
        if (path == null) {
            if (current.endpoints[cell] == pairId) {
                session.controller.dispatch(ConnectPairsAction.Draw(pairId, cell))
                publish()
            }
            return
        }
        if (path.last() == cell) return
        if (path.size >= 2 && path[path.size - 2] == cell && current.activePair == pairId) {
            session.controller.dispatch(ConnectPairsAction.Retrace)
            publish()
            return
        }
        if (session.controller.dispatch(ConnectPairsAction.Draw(pairId, cell)).accepted) {
            publish()
        }
    }

    fun erasePair(pairId: Int) {
        if (session.controller.state.outcome != Outcome.RUNNING) return
        if (session.controller.dispatch(ConnectPairsAction.Erase(pairId)).accepted) {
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

    private fun buildUiState(): ConnectPairsUiState {
        val st = session.controller.state
        var completed = 0
        for ((pairId, path) in st.paths) {
            val eps = st.pairEndpoints[pairId] ?: continue
            if (path.size >= 2 && path.first() in eps && path.last() in eps && path.first() != path.last()) {
                completed++
            }
        }
        val coveredReq = st.pathCells.count { it in st.requiredCells }
        val pct = if (st.requiredCells.isEmpty()) 100 else (coveredReq * 100) / st.requiredCells.size
        return ConnectPairsUiState(
            levelIndex = levelIndex,
            state = st,
            completedPairs = completed,
            coveragePercent = pct.coerceIn(0, 100),
        )
    }

    companion object {
        const val PREFS_NAME = "connect_pairs_progress"
        const val KEY_LEVEL = "level_index"
        private const val BASE_SEED = 50_100L
    }
}
