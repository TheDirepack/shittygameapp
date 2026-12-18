package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.regionlogic.REGION_LOGIC_SIZE
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicAction
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicChange
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicMode
import com.thedirepack.shittygameapp.modes.regionlogic.RegionLogicState
import com.thedirepack.shittygameapp.modes.regionlogic.regionLogicIndex
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RegionLogicUiState(
    val levelIndex: Int,
    val state: RegionLogicState,
    val selectedCell: Int?,
    val difficultyTier: DifficultyTier = DifficultyTier.EASY,
) {
    val outcome: Outcome get() = state.outcome

    val filledCells: Int get() = state.cells.count { it != 0 }

    val clueCells: Int get() = state.clues.size

    fun cellOf(row: Int, col: Int): Int = regionLogicIndex(row, col)

    fun isSelected(index: Int): Boolean = selectedCell == index

    /** Conflicts derived by the rules layer: every cell sharing a unit with a duplicate. */
    fun conflictCells(): Set<Int> = state.conflicts
}

/**
 * ViewModel for `region_logic`. Cell selection, digit assignment and erase all go through
 * the authoritative controller; clue cells are immutable there, so a tap on one is simply
 * refused and the UI keeps it unselected.
 */
class RegionLogicViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(RegionLogicMode(), ModeDifficultyEvaluators.rankedRegionLogicGenerator())

    private var levelIndex: Int = progressStore.load(PlayableMode.REGION_LOGIC.id).currentLevel
    private var session: ModeSession<RegionLogicState, RegionLogicAction, RegionLogicChange> =
        factory.create(binding, levelIndex)
    private var selectedCell: Int? = null

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<RegionLogicUiState> = _uiState.asStateFlow()

    fun selectCell(index: Int) {
        if (state().outcome != Outcome.RUNNING) return
        if (index !in 0 until REGION_LOGIC_SIZE * REGION_LOGIC_SIZE) return
        selectedCell = if (selectedCell == index) null else index
        publish()
    }

    fun assign(value: Int) {
        val index = selectedCell ?: return
        if (state().outcome != Outcome.RUNNING) return
        val row = index / REGION_LOGIC_SIZE
        val col = index % REGION_LOGIC_SIZE
        if (session.controller.dispatch(RegionLogicAction.Assign(row, col, value)).accepted) {
            selectedCell = null
            if (state().outcome == Outcome.WON) {
                progressStore.recordWin(PlayableMode.REGION_LOGIC.id, levelIndex)
            }
        }
        publish()
    }

    fun erase() {
        val index = selectedCell ?: return
        if (state().outcome != Outcome.RUNNING) return
        val row = index / REGION_LOGIC_SIZE
        val col = index % REGION_LOGIC_SIZE
        if (session.controller.dispatch(RegionLogicAction.Clear(row, col)).accepted) {
            selectedCell = null
        }
        publish()
    }

    fun restartLevel() {
        selectedCell = null
        session = factory.create(binding, levelIndex)
        publish()
    }

    fun nextLevel() {
        levelIndex += 1
        selectedCell = null
        progressStore.saveCurrentLevel(PlayableMode.REGION_LOGIC.id, levelIndex)
        session = factory.create(binding, levelIndex)
        publish()
    }

    private fun state(): RegionLogicState = session.controller.state

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): RegionLogicUiState = RegionLogicUiState(
        levelIndex = levelIndex,
        state = state(),
        selectedCell = selectedCell,
        difficultyTier = ModeDifficultyEvaluators.regionLogicEvaluator.evaluate(session.level).tier,
    )

    private companion object {
        const val BASE_SEED = 0x52E60C1L
    }
}