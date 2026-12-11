package com.thedirepack.shittygameapp.session

import com.thedirepack.shittygameapp.core.GameBinding
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.WitnessReport
import org.junit.Assert
import org.junit.Test

/**
 * Replays every registered mode's generated witness through the real controller
 * across seeds and level indices, through the shared [WitnessReplayer] and through
 * an instrumented replay that also checks rejection atomicity and report semantics.
 */
class CrossModeWitnessReplayTest {

    private val registry = StandardGameRegistry.create()

    /** 24 seeds x 6 indices = 144 replays per mode, 2592 across the registry. */
    private val sweepSeeds = (1L..24L).toList()
    private val sweepIndices = (0..5).toList()

    @Test
    fun `shared replayer validates every finite level witness`() {
        for ((id, binding) in registry.games) {
            checkReplayer(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkReplayer(id: String, binding: GameBinding<S, A, R>) {
        for (levelIndex in sweepIndices) {
            for (seed in sweepSeeds) {
                val level = binding.generator.generate(seed, levelIndex)
                if (isEndlessLevel(id, levelIndex)) {
                    checkEndlessReplay(id, binding, level)
                    continue
                }
                val report = WitnessReplayer.replay(binding.mode, level)
                Assert.assertTrue(
                    "$id seed=$seed index=$levelIndex witness rejected: ${report.reason}",
                    report.valid,
                )
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex steps executed",
                    level.witness.size, report.stepsExecuted,
                )
                Assert.assertNull(report.reason)
            }
        }
    }

    /**
     * Endless levels carry no solvability claim, so the finite-puzzle replayer cannot
     * validate them. Their witness is a regression replay: every action must be
     * accepted and the level must never report a win.
     */
    private fun <S : ModeState, A, R> checkEndlessReplay(
        id: String,
        binding: GameBinding<S, A, R>,
        level: GameLevel<S, A>,
    ) {
        val controller = binding.mode.create(level)
        for ((index, step) in level.witness.withIndex()) {
            when (step) {
                is GameWitnessStep.Action -> {
                    val result = controller.dispatch(step.action)
                    Assert.assertTrue(
                        "$id endless seed=${level.seed} index=${level.levelIndex} step=$index " +
                            "was rejected: ${result.rejectionCode}",
                        result.accepted,
                    )
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        Assert.assertNotEquals(
            "$id endless seed=${level.seed} index=${level.levelIndex} claimed a win",
            Outcome.WON, controller.state.outcome,
        )
        // The shared replayer must still not reject the witness outright: the only
        // reason it can report is that an endless game never terminates.
        val report = WitnessReplayer.replay(binding.mode, level)
        Assert.assertFalse("$id endless level reported as valid by the finite replayer", report.valid)
        Assert.assertFalse(
            "$id endless witness was rejected at step ${report.stepsExecuted}: ${report.reason}",
            report.reason?.startsWith("action rejected") == true,
        )
    }

    @Test
    fun `finite levels win and endless levels never claim a win`() {
        for ((id, binding) in registry.games) {
            checkOutcomes(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkOutcomes(id: String, binding: GameBinding<S, A, R>) {
        for (levelIndex in sweepIndices) {
            for (seed in sweepSeeds) {
                val level = binding.generator.generate(seed, levelIndex)
                val outcome = replayTerminal(binding, level).outcome
                if (isEndlessLevel(id, levelIndex)) {
                    Assert.assertNotEquals(
                        "$id is an endless score mode but won at seed=$seed index=$levelIndex",
                        Outcome.WON, outcome,
                    )
                } else {
                    Assert.assertEquals(
                        "$id seed=$seed index=$levelIndex witness must win",
                        Outcome.WON, outcome,
                    )
                    Assert.assertTrue(
                        "$id seed=$seed index=$levelIndex finite witness must not be empty",
                        level.witness.isNotEmpty(),
                    )
                }
            }
        }
    }

    @Test
    fun `generated witnesses stay solvable far into the level progression`() {
        for ((id, binding) in registry.games) {
            checkDeepIndices(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkDeepIndices(id: String, binding: GameBinding<S, A, R>) {
        for (levelIndex in intArrayOf(0, 1, 17, 254, 1000, 9999)) {
            for (seed in sweepSeeds.take(4)) {
                val level = binding.generator.generate(seed, levelIndex)
                Assert.assertEquals("$id index echo", levelIndex, level.levelIndex)
                val outcome = replayTerminal(binding, level).outcome
                if (isEndlessLevel(id, levelIndex)) {
                    Assert.assertNotEquals(
                        "$id endless seed=$seed index=$levelIndex claimed a win",
                        Outcome.WON, outcome,
                    )
                } else {
                    Assert.assertEquals(
                        "$id seed=$seed index=$levelIndex deep witness must win",
                        Outcome.WON, outcome,
                    )
                }
            }
        }
    }

    @Test
    fun `shape board variant alternates by level index as documented`() {
        checkShapeBoardVariants(registry.get("shape_board")!!)
    }

    private fun <S : ModeState, A, R> checkShapeBoardVariants(binding: GameBinding<S, A, R>) {
        for (seed in sweepSeeds.take(8)) {
            for (levelIndex in 0..5) {
                val level = binding.generator.generate(seed, levelIndex)
                val outcome = replayTerminal(binding, level).outcome
                if (levelIndex % 2 == 0) {
                    Assert.assertEquals(
                        "endless index $levelIndex seed=$seed must stay running",
                        Outcome.RUNNING, outcome,
                    )
                } else {
                    Assert.assertEquals(
                        "finite index $levelIndex seed=$seed must win",
                        Outcome.WON, outcome,
                    )
                }
            }
        }
    }

    @Test
    fun `witness replay is deterministic and terminal outcomes are stable`() {
        for ((id, binding) in registry.games) {
            checkDeterminism(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkDeterminism(id: String, binding: GameBinding<S, A, R>) {
        for (levelIndex in sweepIndices) {
            for (seed in sweepSeeds.take(6)) {
                val level = binding.generator.generate(seed, levelIndex)
                val first = witnessStates(binding, level)
                val second = witnessStates(binding, level)
                Assert.assertEquals("$id replay diverged at seed=$seed index=$levelIndex", first, second)
                val controller = binding.mode.create(level)
                controller.play(level.witness)
                val terminal = controller.state
                val outcome = terminal.outcome
                // Stepping after the witness must never change the outcome.
                controller.step()
                Assert.assertEquals(
                    "$id seed=$seed index=$levelIndex step after witness changed the outcome",
                    outcome, controller.state.outcome,
                )
                // Terminal modes reject new gameplay actions without mutation.
                if (outcome != Outcome.RUNNING) {
                    val firstAction = level.witness.firstOrNull { it is GameWitnessStep.Action<*> }
                        ?: continue
                    val before = controller.state
                    val result = controller.dispatch((firstAction as GameWitnessStep.Action<A>).action)
                    Assert.assertFalse(
                        "$id seed=$seed index=$levelIndex accepted an action after $outcome",
                        result.accepted,
                    )
                    Assert.assertNotNull(result.rejectionCode)
                    Assert.assertEquals(
                        "$id seed=$seed index=$levelIndex rejected action mutated state",
                        before, controller.state,
                    )
                    Assert.assertEquals(before, result.state)
                }
            }
        }
    }

    /**
     * A witness from one seed replayed against a level from another seed is the
     * generic way to force an illegal step at an arbitrary index: the same action
     * sequence is typed correctly but references entities that do not exist in
     * this level. The replayer must report the first rejection index, not throw,
     * and the rejected dispatch must not mutate state.
     *
     * Returns the number of levels where an illegal step was observed.
     */
    private fun <S : ModeState, A, R> checkRejection(id: String, binding: GameBinding<S, A, R>): Int {
        var rejectionsObserved = 0
        for (levelIndex in sweepIndices) {
            val level = binding.generator.generate(101L, levelIndex)
            val other = binding.generator.generate(202L, levelIndex)
            if (other.witness.isEmpty() || other.witness == level.witness) continue
            val controller = binding.mode.create(level)
            var firstRejection = -1
            for ((index, step) in other.witness.withIndex()) {
                when (step) {
                    is GameWitnessStep.Action -> {
                        val before = controller.state
                        val result = controller.dispatch(step.action)
                        if (!result.accepted && firstRejection < 0) {
                            firstRejection = index
                            Assert.assertEquals(
                                "$id rejected dispatch mutated state at index=$index",
                                before, controller.state,
                            )
                            Assert.assertEquals(
                                "$id rejected dispatch returned a different state at index=$index",
                                before, result.state,
                            )
                            Assert.assertNotNull(result.rejectionCode)
                        }
                    }
                    GameWitnessStep.Work -> controller.step()
                }
                if (firstRejection >= 0) break
            }
            if (firstRejection >= 0) {
                rejectionsObserved++
                val witness = other.witness.subList(0, firstRejection) + other.witness[firstRejection]
                val corrupted = level.copy(witness = witness)
                val report = WitnessReplayer.replay(binding.mode, corrupted)
                Assert.assertFalse("$id index=$levelIndex illegal witness reported as valid", report.valid)
                Assert.assertEquals(
                    "$id index=$levelIndex steps executed for an illegal witness",
                    firstRejection, report.stepsExecuted,
                )
                Assert.assertNotNull(report.reason)
            }
        }
        return rejectionsObserved
    }

    @Test
    fun `modes with illegal cross-seed steps all report the failure path`() {
        var modesWithRejections = 0
        var levelsWithRejections = 0
        for ((id, binding) in registry.games) {
            val observed = checkRejection(id, binding)
            if (observed > 0) {
                modesWithRejections++
                levelsWithRejections += observed
            }
        }
        println(
            "cross-seed rejection coverage: modes=$modesWithRejections/18 levels=$levelsWithRejections",
        )
        Assert.assertTrue(
            "no mode produced an illegal witness step, so the replayer failure path is untested",
            modesWithRejections >= 10,
        )
    }

    @Test
    fun `replayer rejects an action appended after a terminal win`() {
        for ((id, binding) in registry.games) {
            checkTerminalAppend(id, binding)
        }
    }

    private fun <S : ModeState, A, R> checkTerminalAppend(id: String, binding: GameBinding<S, A, R>) {
        for (levelIndex in sweepIndices) {
            val level = binding.generator.generate(5L, levelIndex)
            if (level.witness.isEmpty()) continue
            val firstAction = level.witness.firstOrNull { it is GameWitnessStep.Action<*> } ?: continue
            val controller = binding.mode.create(level)
            controller.play(level.witness)
            if (controller.state.outcome == Outcome.RUNNING) continue
            val extended = level.copy(witness = level.witness + firstAction)
            val report: WitnessReport = WitnessReplayer.replay(binding.mode, extended)
            Assert.assertFalse("$id index=$levelIndex post-terminal witness reported valid", report.valid)
            Assert.assertEquals(
                "$id index=$levelIndex post-terminal steps executed",
                level.witness.size, report.stepsExecuted,
            )
            Assert.assertNotNull(report.reason)
        }
    }
}