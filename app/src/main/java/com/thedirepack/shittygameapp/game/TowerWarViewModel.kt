package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureAction
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureChange
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureMode
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureOwner
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureState
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Normalized off-grid 2D position `(0..1, 0..1)` for a Tower War node. */
data class TowerNodePos(val x: Float, val y: Float)

data class TowerWarUiState(
    val levelIndex: Int,
    val state: NodeCaptureState,
    val positions: List<TowerNodePos>,
    val subTickFraction: Float,
    val difficultyTier: DifficultyTier,
)

/** ViewModel for off-grid **Tower War** backed by `NodeCaptureMode` + ranked `NodeCaptureGenerator`. */
class TowerWarViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(NodeCaptureMode(), ModeDifficultyEvaluators.rankedNodeCaptureGenerator())

    private var initialLevel = progressStore.load(PlayableMode.TOWER_WAR.id).currentLevel
    private var session: ModeSession<NodeCaptureState, NodeCaptureAction, NodeCaptureChange> =
        factory.create(binding, initialLevel)
    private var positions: List<TowerNodePos> = layoutNodesOffGrid(session.controller.state, initialLevel)
    private var winRecordedForLevel = false
    private var inBackground = true
    private var elapsedInTickMs = 0L

    private val _uiState = MutableStateFlow(buildUiState(0f))
    val uiState: StateFlow<TowerWarUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(FRAME_MS)
                if (!inBackground && session.controller.state.outcome == Outcome.RUNNING) {
                    elapsedInTickMs += FRAME_MS
                    if (elapsedInTickMs >= LOGICAL_TICK_MS) {
                        elapsedInTickMs -= LOGICAL_TICK_MS
                        session.controller.step()
                        if (session.controller.state.outcome == Outcome.WON && !winRecordedForLevel) {
                            winRecordedForLevel = true
                            progressStore.recordWin(PlayableMode.TOWER_WAR.id, session.level.levelIndex)
                        }
                    }
                    _uiState.value = buildUiState((elapsedInTickMs.toFloat() / LOGICAL_TICK_MS).coerceIn(0f, 1f))
                }
            }
        }
    }

    fun launchLink(from: Int, to: Int) {
        if (session.controller.dispatch(NodeCaptureAction.Launch(from, to)).accepted) {
            _uiState.value = buildUiState((elapsedInTickMs.toFloat() / LOGICAL_TICK_MS).coerceIn(0f, 1f))
        }
    }

    fun cancelLink(from: Int, to: Int) {
        if (session.controller.dispatch(NodeCaptureAction.CancelLink(from, to)).accepted) {
            _uiState.value = buildUiState((elapsedInTickMs.toFloat() / LOGICAL_TICK_MS).coerceIn(0f, 1f))
        }
    }

    fun restartLevel() {
        startLevel(session.level.levelIndex)
    }

    fun nextLevel() {
        val next = session.level.levelIndex + 1
        progressStore.saveCurrentLevel(PlayableMode.TOWER_WAR.id, next)
        startLevel(next)
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
    }

    private fun startLevel(levelIndex: Int) {
        winRecordedForLevel = false
        session = factory.create(binding, levelIndex)
        positions = layoutNodesOffGrid(session.controller.state, levelIndex)
        elapsedInTickMs = 0L
        _uiState.value = buildUiState(0f)
    }

    private fun buildUiState(subTick: Float): TowerWarUiState =
        TowerWarUiState(
            levelIndex = session.level.levelIndex,
            state = session.controller.state,
            positions = positions,
            subTickFraction = subTick,
            difficultyTier = ModeDifficultyEvaluators.nodeCaptureEvaluator.evaluate(session.level).tier,
        )

    /**
     * Deterministic off-grid force-relaxed layout: places Player towers near the bottom,
     * Rival towers near the top, and Neutral towers organically across the meadow with
     * repulsion so no two towers overlap.
     */
    private fun layoutNodesOffGrid(state: NodeCaptureState, levelIndex: Int): List<TowerNodePos> {
        val n = state.nodes.size
        val xs = FloatArray(n)
        val ys = FloatArray(n)

        var playerIdx = 0
        var rivalIdx = 0
        var neutralIdx = 0
        val playerCount = state.nodes.count { it.owner == NodeCaptureOwner.PLAYER }.coerceAtLeast(1)
        val rivalCount = state.nodes.count { it.owner == NodeCaptureOwner.RIVAL }.coerceAtLeast(1)
        val neutralCount = state.nodes.count { it.owner == NodeCaptureOwner.NEUTRAL }.coerceAtLeast(1)

        for (i in 0 until n) {
            val hash = ((i * 2654435761L + levelIndex * 97L) and 0xFFL).toFloat() / 255f
            when (state.nodes[i].owner) {
                NodeCaptureOwner.PLAYER -> {
                    xs[i] = ((playerIdx + 0.5f) / playerCount).coerceIn(0.18f, 0.82f) + (hash - 0.5f) * 0.08f
                    ys[i] = 0.83f + (hash - 0.5f) * 0.06f
                    playerIdx++
                }
                NodeCaptureOwner.RIVAL -> {
                    xs[i] = ((rivalIdx + 0.5f) / rivalCount).coerceIn(0.18f, 0.82f) + (hash - 0.5f) * 0.08f
                    ys[i] = 0.16f + (hash - 0.5f) * 0.06f
                    rivalIdx++
                }
                NodeCaptureOwner.NEUTRAL -> {
                    val angle = (neutralIdx.toDouble() / neutralCount) * kotlin.math.PI * 2.0 + levelIndex * 0.7
                    xs[i] = (0.5 + kotlin.math.cos(angle) * 0.30).toFloat()
                    ys[i] = (0.50 + kotlin.math.sin(angle) * 0.20).toFloat()
                    neutralIdx++
                }
            }
        }

        // Force-directed relaxation (repulsion + gentle edge attraction) for organic spacing.
        repeat(45) {
            val fx = FloatArray(n)
            val fy = FloatArray(n)
            for (i in 0 until n) {
                for (j in i + 1 until n) {
                    val dx = xs[i] - xs[j]
                    val dy = ys[i] - ys[j]
                    val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(0.02f)
                    if (dist < 0.28f) {
                        val push = (0.28f - dist) * 0.18f
                        val nx = dx / dist
                        val ny = dy / dist
                        fx[i] += nx * push
                        fy[i] += ny * push
                        fx[j] -= nx * push
                        fy[j] -= ny * push
                    }
                }
            }
            for (e in state.edges) {
                val dx = xs[e.b] - xs[e.a]
                val dy = ys[e.b] - ys[e.a]
                val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(0.01f)
                if (dist > 0.36f) {
                    val pull = (dist - 0.36f) * 0.04f
                    val nx = dx / dist
                    val ny = dy / dist
                    fx[e.a] += nx * pull
                    fy[e.a] += ny * pull
                    fx[e.b] -= nx * pull
                    fy[e.b] -= ny * pull
                }
            }
            for (i in 0 until n) {
                xs[i] = (xs[i] + fx[i]).coerceIn(0.14f, 0.86f)
                ys[i] = (ys[i] + fy[i]).coerceIn(0.13f, 0.87f)
            }
        }

        return (0 until n).map { TowerNodePos(xs[it], ys[it]) }
    }

    private companion object {
        const val BASE_SEED = 0x70E4BA5EL
        const val FRAME_MS = 16L
        const val LOGICAL_TICK_MS = 520L
    }
}
