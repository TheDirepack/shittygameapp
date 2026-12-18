package com.thedirepack.shittygameapp.levelgen

import com.thedirepack.shittygameapp.core.GameActionResult
import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameStepResult
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.LevelSimulationReport
import com.thedirepack.shittygameapp.core.LevelSimulator
import com.thedirepack.shittygameapp.core.LevelSearchSpace
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.SimulationOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A tiny deterministic family of levels for exercising [VerifiedLevelGenerator]:
 * a one-dimensional walk from [WalkState.position] to [WalkState.target] where a level
 * is winnable exactly when the target is reachable within the budget.
 */
private data class WalkState(
    val position: Int,
    val target: Int,
    val stepsLeft: Int,
    override val outcome: Outcome,
) : ModeState

private sealed interface WalkAction {
    data object Left : WalkAction
    data object Right : WalkAction
}

private class WalkController(
    override val level: GameLevel<WalkState, WalkAction>,
    initialState: WalkState,
) : GameController<WalkState, WalkAction, Unit> {
    private var current: WalkState = initialState
    override val state: WalkState get() = current

    override fun dispatch(action: WalkAction): GameActionResult<WalkState> {
        if (state.outcome != Outcome.RUNNING) return GameActionResult(false, state, "GAME_FINISHED")
        val delta = if (action == WalkAction.Right) 1 else -1
        val next = state.copy(position = state.position + delta, stepsLeft = state.stepsLeft - 1)
        current = next.copy(
            outcome = when {
                next.position == state.target -> Outcome.WON
                next.stepsLeft <= 0 -> Outcome.LOST
                else -> Outcome.RUNNING
            },
        )
        return GameActionResult(true, current)
    }

    override fun step(): GameStepResult<WalkState, Unit> = GameStepResult(state, emptyList())
}

/**
 * Delegate generator: the candidate index decides the target distance, so candidates
 * 0 and 1 are unwinnable inside the budget and candidate 2 is winnable.
 */
private class WalkGenerator(
    private val winnableFromCandidate: Int = 2,
) : ModeLevelGenerator<WalkState, WalkAction> {
    override val id: String = "walk"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<WalkState, WalkAction> {
        val distance = (levelIndex + (seed.toInt() and 0x3)) % 5
        val winnable = distance <= winnableFromCandidate
        val target = if (winnable) distance else distance + 10
        return GameLevel(
            gameId = id,
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = WalkState(0, target, distance + 1, Outcome.RUNNING),
            witness = emptyList(),
        )
    }
}

private val walkSimulator = object : LevelSimulator<WalkState, WalkAction> {
    override fun simulate(level: GameLevel<WalkState, WalkAction>): LevelSimulationReport {
        val search = com.thedirepack.shittygameapp.core.BoundedActionSearch(
            LevelSearchSpace<WalkState, WalkAction> { state ->
                listOf(WalkAction.Right, WalkAction.Left).mapNotNull { action ->
                    val result = WalkController(level, state).dispatch(action)
                    if (result.accepted) GameWitnessStep.Action(action) to result.state else null
                }
            },
            nodeBudget = 5_000,
        )
        return search.search(level.initialState)
    }
}

/**
 * [VerifiedLevelGenerator] only emits levels its simulator proves playable, retrying
 * bounded candidates deterministically.
 */
class VerifiedLevelGeneratorTest {

    @Test
    fun `skips unwinnable candidates and emits the first verified one`() {
        val generator = VerifiedLevelGenerator(
            delegate = WalkGenerator(winnableFromCandidate = 2),
            simulator = walkSimulator,
            requirement = SolvabilityRequirement.WinRequired,
            maxCandidates = 12,
        )
        for (levelIndex in 0..6) {
            val verified = generator.generateVerified(11L, levelIndex)
            assertTrue(
                "level $levelIndex must be verified, got ${verified.report.outcome}",
                verified.report.isProvenWin,
            )
            assertEquals("level $levelIndex", levelIndex, verified.level.levelIndex)
            assertEquals("level $levelIndex", 11L, verified.level.seed)
            assertTrue(verified.report.actionCount >= 0)
        }
    }

    @Test
    fun `generation is deterministic for the same seed and level`() {
        val generator = VerifiedLevelGenerator(WalkGenerator(), walkSimulator, maxCandidates = 8)
        val first = generator.generate(5L, 3)
        val second = generator.generate(5L, 3)
        assertEquals(first, second)
    }

    @Test
    fun `a generator whose candidates never verify fails loudly`() {
        val generator = VerifiedLevelGenerator(
            delegate = WalkGenerator(winnableFromCandidate = -1),
            simulator = walkSimulator,
            requirement = SolvabilityRequirement.WinRequired,
            maxCandidates = 4,
        )
        val ex = assertThrows(IllegalStateException::class.java) { generator.generate(1L, 0) }
        assertTrue(ex.message!!.contains("no verified level"))
    }

    @Test
    fun `survive-step requirements accept deep runs and reject shallow ones`() {
        val survive = VerifiedLevelGenerator(
            delegate = WalkGenerator(winnableFromCandidate = 2),
            simulator = walkSimulator,
            requirement = SolvabilityRequirement.SurviveSteps(minSteps = 2),
            maxCandidates = 12,
        )
        val verified = survive.generateVerified(7L, 1)
        assertTrue("a surviving run is accepted", verified.report.steps.size >= 2)

        val impossible = VerifiedLevelGenerator(
            delegate = WalkGenerator(winnableFromCandidate = 2),
            simulator = walkSimulator,
            requirement = SolvabilityRequirement.SurviveSteps(minSteps = 10_000),
            maxCandidates = 4,
        )
        assertThrows(IllegalStateException::class.java) { impossible.generate(7L, 1) }
    }

    @Test
    fun `verified metadata keeps the delegate id and version`() {
        val generator = VerifiedLevelGenerator(WalkGenerator(), walkSimulator, maxCandidates = 6)
        val level = generator.generate(3L, 2)
        assertEquals("walk", level.generatorId)
        assertEquals(1, level.generatorVersion)
        assertFalse(level.witness.isNotEmpty())
        assertEquals(Outcome.RUNNING, level.initialState.outcome)
    }

    @Test
    fun `a losing simulation is not a proven win`() {
        val unwinnable = WalkGenerator(winnableFromCandidate = -1).generate(1L, 0)
        val report = walkSimulator.simulate(unwinnable)
        assertEquals(SimulationOutcome.RUNNING, report.outcome)
        assertTrue(report.searchExhausted)
        assertFalse(report.isProvenWin)
        assertTrue(report.isProvenDeadEnd)
    }
}