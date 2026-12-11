package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Deterministic `rope_release` level generator.
 *
 * Levels are authored topology templates (cycled by levelIndex) with seeded,
 * bounded variation. Every candidate layout is validated by simulating the
 * canonical cut-all solution through the same physics the controller uses; only a
 * layout that captures the payload within the flight budget is emitted. Failing
 * candidates retry on independent RNG streams with a shrinking jitter ladder down
 * to the authored default, so generation is deterministic, bounded, and always
 * solvable.
 *
 * The witness cuts every joint in stable id order followed by exactly the number
 * of `Work` ticks the validation needed to reach the receiver; replaying it
 * through [RopeReleaseController] wins without bypassing any rule.
 */
class RopeReleaseGenerator : ModeLevelGenerator<RopeReleaseState, RopeReleaseAction> {

    override val id: String = RopeReleaseMode.GAME_ID

    override val version: Int = GENERATOR_VERSION

    override fun generate(seed: Long, levelIndex: Int): GameLevel<RopeReleaseState, RopeReleaseAction> {
        require(levelIndex >= 0) { "levelIndex must be non-negative" }
        val template = TEMPLATES[Math.floorMod(levelIndex, TEMPLATES.size)]
        for (attempt in JITTER_LADDER.indices) {
            val rngSeed = RopeDeterministicRandom.deriveSeed(id, version, seed, levelIndex, attempt.toLong())
            val candidate = template.layout(RopeDeterministicRandom(rngSeed), JITTER_LADDER[attempt])
            val solved = RopePhysics.simulateToTerminal(released(candidate))
            if (solved.outcome == Outcome.WON && solved.payload.phase == RopePayloadPhase.CAPTURED) {
                val level = buildLevel(seed, levelIndex, candidate, solved.flightTicks)
                verifyWitness(level)
                return level
            }
        }
        throw IllegalStateException(
            "rope_release template ${template.name} produced no solvable layout " +
                "for seed=$seed levelIndex=$levelIndex",
        )
    }

    /** Cuts every joint, mirroring the final controller state after the witness actions. */
    private fun released(state: RopeReleaseState): RopeReleaseState = state.copy(
        joints = state.joints.map { it.copy(cut = true) },
        payload = state.payload.copy(phase = RopePayloadPhase.FALLING),
    )

    private fun buildLevel(
        seed: Long,
        levelIndex: Int,
        state: RopeReleaseState,
        flightTicks: Int,
    ): GameLevel<RopeReleaseState, RopeReleaseAction> {
        val cutActions = state.joints
            .sortedBy { it.id }
            .map { joint -> GameWitnessStep.Action<RopeReleaseAction>(RopeReleaseAction.CutJoint(joint.id)) }
        val workSteps = List(flightTicks) { GameWitnessStep.Work }
        return GameLevel(
            gameId = RopeReleaseMode.GAME_ID,
            rulesVersion = RopeReleaseMode.RULES_VERSION,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = state,
            witness = cutActions + workSteps,
        )
    }

    /** Replays the emitted witness through the real controller as a self-check. */
    private fun verifyWitness(level: GameLevel<RopeReleaseState, RopeReleaseAction>) {
        val controller = RopeReleaseController(level)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    check(result.accepted) {
                        "rope_release witness action ${step.action} was rejected"
                    }
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        check(controller.state.outcome == Outcome.WON) {
            "rope_release witness did not win through the real controller"
        }
    }

    companion object {
        const val GENERATOR_VERSION = 1

        private val TEMPLATES: List<RopeTemplate> = listOf(
            ChuteDropTemplate(),
            OffsetGatesTemplate(),
            TwinPillarTemplate(),
        )

        /** Bounded variation ladder; the final entry is the guaranteed default layout. */
        private val JITTER_LADDER = doubleArrayOf(1.0, 0.5, 0.25, 0.0)
    }
}
