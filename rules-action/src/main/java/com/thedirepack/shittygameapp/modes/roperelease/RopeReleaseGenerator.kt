package com.thedirepack.shittygameapp.modes.roperelease

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Deterministic `rope_release` level generator.
 *
 * Levels are authored topology templates (cycled by levelIndex) with seeded,
 * bounded variation. Every candidate layout is validated by simulating its
 * solution through the same physics the controller uses; only a layout that
 * captures the payload within the flight budget is emitted. Failing candidates
 * retry on independent RNG streams with a shrinking jitter ladder down to the
 * authored default, so generation is deterministic, bounded, and always
 * solvable.
 *
 * Difficulty geometry (buoyancy bubbles, spike hazards) is added by hazard tier,
 * which rises once every [HAZARD_CYCLE] pass over the templates and is capped at
 * [HAZARD_HEAVY]. Templates place hazards off the winning line, so a tier never
 * turns a solvable layout into an unsolvable one; the witness search still
 * validates every emitted layout tick for tick.
 */
class RopeReleaseGenerator : ModeLevelGenerator<RopeReleaseState, RopeReleaseAction> {

    override val id: String = RopeReleaseMode.GAME_ID

    override val version: Int = GENERATOR_VERSION

    override fun generate(seed: Long, levelIndex: Int): GameLevel<RopeReleaseState, RopeReleaseAction> {
        require(levelIndex >= 0) { "levelIndex must be non-negative" }
        val template = TEMPLATES[Math.floorMod(levelIndex, TEMPLATES.size)]
        val hazardTier = hazardTierFor(levelIndex)
        for (attempt in JITTER_LADDER.indices) {
            val rngSeed = RopeDeterministicRandom.deriveSeed(id, version, seed, levelIndex, attempt.toLong())
            val candidate = template.layout(RopeDeterministicRandom(rngSeed), JITTER_LADDER[attempt], hazardTier)
            val witness = findWitness(template, candidate) ?: continue
            val level = GameLevel(
                gameId = RopeReleaseMode.GAME_ID,
                rulesVersion = RopeReleaseMode.RULES_VERSION,
                generatorId = id,
                generatorVersion = version,
                seed = seed,
                levelIndex = levelIndex,
                initialState = candidate,
                witness = witness,
            )
            verifyWitness(level)
            return level
        }
        throw IllegalStateException(
            "rope_release template ${template.name} produced no solvable layout " +
                "for seed=$seed levelIndex=$levelIndex",
        )
    }

    private fun findWitness(
        template: RopeTemplate,
        candidate: RopeReleaseState,
    ): List<GameWitnessStep<RopeReleaseAction>>? {
        if (template is PendulumSwingTemplate) {
            return findSwingWitness(candidate)
        }
        val solved = RopePhysics.simulateToTerminal(released(candidate))
        if (solved.outcome != Outcome.WON || solved.payload.phase != RopePayloadPhase.CAPTURED) {
            return null
        }
        val cutActions = candidate.joints
            .sortedBy { it.id }
            .map { joint -> GameWitnessStep.Action<RopeReleaseAction>(RopeReleaseAction.CutJoint(joint.id)) }
        val workSteps = List(solved.flightTicks) { GameWitnessStep.Work }
        return cutActions + workSteps
    }

    /**
     * Searches swing duration in `1..MAX_SWING_TICKS` after cutting `j1` to find
     * a release of `j2` that lands in the receiver, preferring runs that collect
     * the most stars with the earliest winning timing.
     */
    private fun findSwingWitness(candidate: RopeReleaseState): List<GameWitnessStep<RopeReleaseAction>>? {
        val dummyLevel = GameLevel<RopeReleaseState, RopeReleaseAction>(
            gameId = RopeReleaseMode.GAME_ID,
            rulesVersion = RopeReleaseMode.RULES_VERSION,
            generatorId = id,
            generatorVersion = version,
            seed = 0L,
            levelIndex = 0,
            initialState = candidate,
            witness = emptyList(),
        )
        val swinging = RopeReleaseController(dummyLevel)
        if (!swinging.dispatch(RopeReleaseAction.CutJoint("j1")).accepted) return null

        var bestSwingTicks = -1
        var bestFlightTicks = -1
        var bestStars = -1

        for (swingTicks in 1..MAX_SWING_TICKS) {
            swinging.step()
            if (swinging.state.outcome != Outcome.RUNNING) break
            val probe = RopeReleaseController(dummyLevel, swinging.state)
            if (!probe.dispatch(RopeReleaseAction.CutJoint("j2")).accepted) continue
            val solved = RopePhysics.simulateToTerminal(probe.state)
            if (solved.outcome == Outcome.WON && solved.payload.phase == RopePayloadPhase.CAPTURED) {
                val stars = solved.collectedIds.size
                if (stars > bestStars) {
                    bestStars = stars
                    bestSwingTicks = swingTicks
                    bestFlightTicks = solved.flightTicks
                    if (stars == candidate.world.collectibles.size) break
                }
            }
        }
        if (bestSwingTicks < 0) return null

        return buildList {
            add(GameWitnessStep.Action(RopeReleaseAction.CutJoint("j1")))
            repeat(bestSwingTicks) { add(GameWitnessStep.Work) }
            add(GameWitnessStep.Action(RopeReleaseAction.CutJoint("j2")))
            repeat(bestFlightTicks) { add(GameWitnessStep.Work) }
        }
    }

    /** Cuts every joint, mirroring the final controller state after the witness actions. */
    private fun released(state: RopeReleaseState): RopeReleaseState = state.copy(
        joints = state.joints.map { it.copy(cut = true) },
        payload = state.payload.copy(phase = RopePayloadPhase.FALLING),
    )

    /** Rises once every [HAZARD_CYCLE] passes over the templates, capped at [HAZARD_HEAVY]. */
    private fun hazardTierFor(levelIndex: Int): Int =
        (levelIndex / (TEMPLATES.size * HAZARD_CYCLE)).coerceAtMost(HAZARD_HEAVY)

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
        private const val MAX_SWING_TICKS = 90

        private val TEMPLATES: List<RopeTemplate> = listOf(
            ChuteDropTemplate(),
            OffsetGatesTemplate(),
            TwinPillarTemplate(),
            PendulumSwingTemplate(),
        )

        /** Bounded variation ladder; the final entry is the guaranteed default layout. */
        private val JITTER_LADDER = doubleArrayOf(1.0, 0.5, 0.25, 0.0)

        /** Template passes before the first hazard tier appears. */
        const val HAZARD_CYCLE = 4
    }
}
