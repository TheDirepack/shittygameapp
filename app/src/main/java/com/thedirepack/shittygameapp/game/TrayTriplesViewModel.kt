package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesAction
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesItem
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesMode
import com.thedirepack.shittygameapp.modes.traytriples.TrayTriplesState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TrayTriplesUiState(
    val levelIndex: Int,
    val state: TrayTriplesState,
    val exposedIds: Set<String>,
    val difficultyTier: DifficultyTier,
) {
    val outcome: Outcome get() = state.outcome
}

class TrayTriplesViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(TrayTriplesMode(), ModeDifficultyEvaluators.rankedTrayTriplesGenerator())

    private var levelIndex: Int = progressStore.load(PlayableMode.TRAY_TRIPLES.id).currentLevel
    private var session: ModeSession<TrayTriplesState, TrayTriplesAction, Unit> =
        factory.create(binding, levelIndex)

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<TrayTriplesUiState> = _uiState.asStateFlow()

    fun tapItem(itemId: String) {
        if (session.controller.state.outcome != Outcome.RUNNING) return
        val result = session.controller.dispatch(TrayTriplesAction.Tap(itemId))
        if (result.accepted) {
            if (session.controller.state.outcome == Outcome.WON) {
                progressStore.recordWin(PlayableMode.TRAY_TRIPLES.id, levelIndex)
            }
            publish()
        }
    }

    fun resetLevel() {
        session = factory.create(binding, levelIndex)
        publish()
    }

    fun nextLevel() {
        levelIndex += 1
        progressStore.saveCurrentLevel(PlayableMode.TRAY_TRIPLES.id, levelIndex)
        session = factory.create(binding, levelIndex)
        publish()
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): TrayTriplesUiState {
        val st = session.controller.state
        val topByCell = HashMap<Pair<Int, Int>, TrayTriplesItem>()
        for (item in st.boardItems) {
            val key = item.cellX to item.cellY
            val cur = topByCell[key]
            if (cur == null || item.layer > cur.layer) {
                topByCell[key] = item
            }
        }
        return TrayTriplesUiState(
            levelIndex = levelIndex,
            state = st,
            exposedIds = topByCell.values.mapTo(HashSet()) { it.id },
            difficultyTier = ModeDifficultyEvaluators.trayTriplesEvaluator.evaluate(session.level).tier,
        )
    }

    private companion object {
        const val BASE_SEED = 90_500L
    }
}
