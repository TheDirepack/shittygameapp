package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import java.util.Random

/**
 * Deterministic `crowd_lanes` generator.
 *
 * Levels scale cleanly with [levelIndex] across lanes (2..3) and stages (3..4),
 * placing helpful arithmetic gates on a guaranteed winning lane and decoy/hazard
 * gates on rival lanes. The emitted witness aims at the winning lane, holds fire,
 * and steps until the real controller declares [Outcome.WON].
 */
class CrowdLaneGenerator : ModeLevelGenerator<CrowdLaneModeState, CrowdLaneAction> {
    override val id = "crowd_lanes"
    override val version = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<CrowdLaneModeState, CrowdLaneAction> {
        require(levelIndex >= 0)
        val random = Random(mixSeed(seed, levelIndex))
        val lanes = if (levelIndex == 0) 2 else 3
        val stages = if (levelIndex <= 1) 3 else 4
        val fireInterval = 1 + (levelIndex % 2)
        val baseStrength = if (levelIndex >= 4) 2 else 1
        val strengthCap = 60

        val winningLane = random.nextInt(lanes)
        val gates = ArrayList<CrowdLaneGate>()

        val mult = 2 + random.nextInt(2)
        val addBonus = 2 + random.nextInt(2)
        gates += CrowdLaneGate(winningLane, 0, GateOperation.Multiply(mult))
        gates += CrowdLaneGate(winningLane, 1, GateOperation.Add(addBonus))
        if (stages >= 4 && random.nextBoolean()) {
            gates += CrowdLaneGate(winningLane, 2, GateOperation.Add(1 + random.nextInt(2)))
        }

        for (lane in 0 until lanes) {
            if (lane == winningLane) continue
            gates += CrowdLaneGate(lane, 0, GateOperation.Add(1))
            gates += CrowdLaneGate(lane, 1, GateOperation.Divide(2))
            if (stages >= 3 && random.nextBoolean()) {
                gates += CrowdLaneGate(lane, 2, GateOperation.Add(-1))
            }
        }

        val winPerShot = laneArrivalStrength(winningLane, stages, gates, baseStrength, strengthCap)
        val shotsNeeded = 3 + random.nextInt(3)
        val totalWinningStrength = winPerShot * shotsNeeded
        val barrierThreshold = ((totalWinningStrength * 40) / 100).coerceAtLeast(1)
        val targetHealth = ((totalWinningStrength * 55) / 100).coerceAtLeast(1)
        val ammunition = shotsNeeded + 2

        val config = CrowdLaneConfig(
            lanes = lanes,
            stages = stages,
            gates = gates,
            baseStrength = baseStrength,
            strengthCap = strengthCap,
            fireInterval = fireInterval,
            barrierThreshold = barrierThreshold,
            targetHealth = targetHealth,
            ammunition = ammunition,
        )

        val initialState = CrowdLaneModeState(config, CrowdLaneMechanic(config).initialState())
        val provisionalLevel = GameLevel<CrowdLaneModeState, CrowdLaneAction>(
            gameId = id,
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = emptyList(),
        )

        val controller = CrowdLaneMode().create(provisionalLevel)
        val witness = ArrayList<GameWitnessStep<CrowdLaneAction>>()
        val aim = CrowdLaneAction.Aim(winningLane)
        check(controller.dispatch(aim).accepted)
        witness += GameWitnessStep.Action(aim)
        val fire = CrowdLaneAction.SetFiring(true)
        check(controller.dispatch(fire).accepted)
        witness += GameWitnessStep.Action(fire)

        val maxTicks = stages + ammunition * fireInterval + 4
        var ticks = 0
        while (controller.state.outcome == Outcome.RUNNING && ticks < maxTicks) {
            controller.step()
            witness += GameWitnessStep.Work
            ticks++
        }
        check(controller.state.outcome == Outcome.WON) {
            "crowd_lanes witness did not win for seed=$seed levelIndex=$levelIndex"
        }

        val level = provisionalLevel.copy(witness = witness)
        verifyWitness(level)
        return level
    }

    private fun laneArrivalStrength(
        lane: Int,
        stages: Int,
        gates: List<CrowdLaneGate>,
        baseStrength: Int,
        strengthCap: Int,
    ): Int {
        var strength = baseStrength
        for (stage in 0 until stages) {
            val op = gates.firstOrNull { it.lane == lane && it.stage == stage }?.operation
            strength = GateMath.process(strength, op?.let { GateDef("fixed", it) }, strengthCap)
        }
        return strength
    }

    private fun verifyWitness(level: GameLevel<CrowdLaneModeState, CrowdLaneAction>) {
        val controller = CrowdLaneMode().create(level)
        for (step in level.witness) {
            when (step) {
                is GameWitnessStep.Action -> check(controller.dispatch(step.action).accepted)
                GameWitnessStep.Work -> controller.step()
            }
        }
        check(controller.state.outcome == Outcome.WON)
    }

    private fun mixSeed(seed: Long, levelIndex: Int): Long {
        var z = seed xor (levelIndex.toLong() * -0x61c8864680b583ebL)
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }
}
