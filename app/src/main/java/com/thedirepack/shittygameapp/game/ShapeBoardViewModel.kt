package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardAction
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardChange
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardGenerator
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardMode
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeBoardState
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeCatalog
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ShapeBoardUiState(
    val runIndex: Int,
    val state: ShapeBoardState,
    val selectedOfferId: String?,
    val rotation: Int,
    val bestScore: Long,
    val difficultyTier: DifficultyTier = DifficultyTier.EASY,
) {
    val outcome: Outcome get() = state.outcome

    fun canPlaceAt(row: Int, col: Int): Boolean {
        val offer = state.offers.firstOrNull { it.id == selectedOfferId } ?: return false
        val cells = ShapeCatalog.transformed(offer.shapeId, rotation)
        return cells.all { offset ->
            val pos = GridPosition(row + offset.row, col + offset.column)
            state.grid.contains(pos) && pos !in state.grid.occupied
        }
    }
}

class ShapeBoardViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(
        ShapeBoardMode(),
        ModeDifficultyEvaluators.rankedShapeBoardGenerator(),
    )

    private var runIndex: Int = 0
    private var bestScore: Long = progressStore.load(PlayableMode.SHAPE_BOARD.id).bestScore
    private var session: ModeSession<ShapeBoardState, ShapeBoardAction, ShapeBoardChange> =
        factory.create(binding, runIndex)
    private var selectedOfferId: String? = session.controller.state.offers.firstOrNull()?.id
    private var rotation: Int = 0

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<ShapeBoardUiState> = _uiState.asStateFlow()

    fun selectOffer(offerId: String) {
        if (selectedOfferId == offerId) {
            rotation = (rotation + 1) % 4
        } else if (session.controller.state.offers.any { it.id == offerId }) {
            selectedOfferId = offerId
            rotation = 0
        }
        publish()
    }

    fun rotateSelected() {
        if (selectedOfferId != null) {
            rotation = (rotation + 1) % 4
            publish()
        }
    }

    fun placeAt(row: Int, col: Int): Boolean {
        val offerId = selectedOfferId ?: return false
        if (session.controller.state.outcome != Outcome.RUNNING) return false
        val result = session.controller.dispatch(
            ShapeBoardAction.Place(offerId = offerId, rotation = rotation, row = row, column = col),
        )
        if (result.accepted) {
            val nextOffers = session.controller.state.offers
            if (nextOffers.none { it.id == selectedOfferId }) {
                selectedOfferId = nextOffers.firstOrNull()?.id
                rotation = 0
            }
            publish()
        }
        return result.accepted
    }

    fun restartRun() {
        runIndex++
        session = factory.create(binding, runIndex)
        selectedOfferId = session.controller.state.offers.firstOrNull()?.id
        rotation = 0
        publish()
    }

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun buildUiState(): ShapeBoardUiState {
        val st = session.controller.state
        if (st.score > bestScore) {
            bestScore = progressStore.recordBestScore(PlayableMode.SHAPE_BOARD.id, st.score)
        }
        val validSelection = if (st.offers.any { it.id == selectedOfferId }) {
            selectedOfferId
        } else {
            st.offers.firstOrNull()?.id
        }
        selectedOfferId = validSelection
        return ShapeBoardUiState(
            runIndex = runIndex,
            state = st,
            selectedOfferId = validSelection,
            rotation = rotation,
            bestScore = bestScore,
        )
    }

    private companion object {
        const val BASE_SEED = 80_400L
    }
}
