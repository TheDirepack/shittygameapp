package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thedirepack.shittygameapp.core.DifficultyTier
import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.LineSegment
import com.thedirepack.shittygameapp.core.ModeSession
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.modes.roperelease.RopePayloadPhase
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseAction
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseChange
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseMode
import com.thedirepack.shittygameapp.modes.roperelease.RopeReleaseState
import com.thedirepack.shittygameapp.modes.roperelease.RopeSwipe
import com.thedirepack.shittygameapp.session.DefaultSessionFactory
import com.thedirepack.shittygameapp.session.ModeDifficultyEvaluators
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RopeReleaseUiState(
    val levelIndex: Int,
    val state: RopeReleaseState,
    val difficultyTier: DifficultyTier = DifficultyTier.EASY,
) {
    val totalStars: Int get() = state.world.collectibles.size
    val collectedStars: Int get() = state.collectedIds.size
    val uncutCount: Int get() = state.joints.count { !it.cut }
    val isSwinging: Boolean
        get() = state.payload.phase == RopePayloadPhase.SUSPENDED && state.joints.any { it.cut }
}

class RopeReleaseViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ModeSnapshotStore(application)
    private val progressStore = HubProgressStore(application)
    private val factory = DefaultSessionFactory(BASE_SEED)
    private val binding = GameBinding(RopeReleaseMode(), ModeDifficultyEvaluators.rankedRopeReleaseGenerator())

    private var session: ModeSession<RopeReleaseState, RopeReleaseAction, RopeReleaseChange> =
        restoreOrStart()
    private var inBackground = true

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<RopeReleaseUiState> = _uiState.asStateFlow()

    init {
        saveSnapshot()
        viewModelScope.launch {
            var ticksSinceSave = 0
            while (isActive) {
                delay(STEP_INTERVAL_MS)
                val current = session.controller.state
                if (!inBackground && current.outcome == Outcome.RUNNING && current.joints.any { it.cut }) {
                    session.controller.step()
                    publish()
                    ticksSinceSave++
                    if (session.controller.state.outcome != Outcome.RUNNING || ticksSinceSave >= SAVE_EVERY_TICKS) {
                        saveSnapshot()
                        ticksSinceSave = 0
                    }
                }
            }
        }
    }

    fun cutJoint(jointId: String) {
        if (session.controller.dispatch(RopeReleaseAction.CutJoint(jointId)).accepted) {
            publish()
            saveSnapshot()
        }
    }

    fun applySwipe(x1: Double, y1: Double, x2: Double, y2: Double) {
        if (session.controller.state.outcome != Outcome.RUNNING) return
        if (!x1.isFinite() || !y1.isFinite() || !x2.isFinite() || !y2.isFinite()) return
        val ids = RopeSwipe.crossedJointIds(session.controller.state, LineSegment(x1, y1, x2, y2))
        var anyCut = false
        for (jointId in ids) {
            if (session.controller.state.outcome != Outcome.RUNNING) break
            if (session.controller.dispatch(RopeReleaseAction.CutJoint(jointId)).accepted) {
                anyCut = true
            }
        }
        if (anyCut) {
            publish()
            saveSnapshot()
        }
    }

    fun cutNearestRope(worldX: Double, worldY: Double, maxDistance: Double) {
        val current = session.controller.state
        if (current.outcome != Outcome.RUNNING) return
        val anchors = current.world.anchors.associateBy { it.id }
        val px = current.payload.x.toDouble()
        val py = current.payload.y.toDouble()
        var bestId: String? = null
        var bestDist = maxDistance
        for (joint in current.joints) {
            if (joint.cut) continue
            val anchor = anchors[joint.anchorId] ?: continue
            val dist = pointToSegmentDistance(worldX, worldY, anchor.x.toDouble(), anchor.y.toDouble(), px, py)
            if (dist < bestDist) {
                bestDist = dist
                bestId = joint.id
            }
        }
        if (bestId != null) cutJoint(bestId)
    }

    private fun pointToSegmentDistance(
        px: Double,
        py: Double,
        ax: Double,
        ay: Double,
        bx: Double,
        by: Double,
    ): Double {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq <= 1e-6) return StrictMath.hypot(px - ax, py - ay)
        val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0.0, 1.0)
        return StrictMath.hypot(px - (ax + t * abx), py - (ay + t * aby))
    }

    fun restartLevel() {
        startLevel(session.level.levelIndex)
    }

    fun nextLevel() {
        val current = session.level.levelIndex
        progressStore.recordWin(
            modeId = PlayableMode.ROPE_RELEASE.id,
            completedLevelIndex = current,
            starsEarned = session.controller.state.collectedIds.size,
        )
        progressStore.saveCurrentLevel(PlayableMode.ROPE_RELEASE.id, current + 1)
        startLevel(current + 1)
    }

    fun setInBackground(background: Boolean) {
        inBackground = background
        if (background) saveSnapshot()
    }

    private fun startLevel(levelIndex: Int) {
        session = factory.create(binding, levelIndex)
        publish()
        saveSnapshot()
    }

    private fun restoreOrStart(): ModeSession<RopeReleaseState, RopeReleaseAction, RopeReleaseChange> {
        val snapshot = store.load(RopeReleaseMode.GAME_ID, RopeReleaseCodec)
        if (snapshot != null) {
            runCatching {
                return factory.create(binding, snapshot.levelIndex, restoredSnapshot = snapshot)
            }
        }
        return factory.create(binding, INITIAL_LEVEL_INDEX)
    }

    private fun buildUiState(): RopeReleaseUiState =
        RopeReleaseUiState(
            levelIndex = session.level.levelIndex,
            state = session.controller.state,
            difficultyTier = ModeDifficultyEvaluators.ropeReleaseEvaluator.evaluate(session.level).tier,
        )

    private fun publish() {
        _uiState.value = buildUiState()
    }

    private fun saveSnapshot() {
        store.save(session.snapshot(), RopeReleaseCodec)
    }

    private companion object {
        const val BASE_SEED = 0x51EED5L
        const val INITIAL_LEVEL_INDEX = 0
        const val STEP_INTERVAL_MS = 16L
        const val SAVE_EVERY_TICKS = 6
    }
}
