package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import java.util.Random

class CrowdLaneGenerator : ModeLevelGenerator<CrowdLaneModeState, CrowdLaneAction> {
    override val id = "crowd_lanes"
    override val version = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<CrowdLaneModeState, CrowdLaneAction> {
        require(levelIndex >= 0)
        val random = Random(seed * 1_000_003L + levelIndex)
        val lane = random.nextInt(2)
        val factor = 2 + random.nextInt(2)
        val config = CrowdLaneConfig(
            lanes = 2,
            stages = 2,
            gates = listOf(CrowdLaneGate(lane, 0, GateOperation.Multiply(factor))),
            baseStrength = 1,
            strengthCap = 10,
            fireInterval = 1,
            barrierThreshold = factor,
            targetHealth = factor,
            ammunition = 2,
        )
        val witness: List<GameWitnessStep<CrowdLaneAction>> = listOf(
            GameWitnessStep.Action(CrowdLaneAction.Aim(lane)),
            GameWitnessStep.Action(CrowdLaneAction.SetFiring(true)),
            GameWitnessStep.Work,
            GameWitnessStep.Work,
            GameWitnessStep.Work,
            GameWitnessStep.Work,
        )
        val level = GameLevel(
            gameId = id,
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = CrowdLaneModeState(config, CrowdLaneMechanic(config).initialState()),
            witness = witness,
        )
        val controller = CrowdLaneMode().create(level)
        for (step in witness) {
            when (step) {
                is GameWitnessStep.Action -> check(controller.dispatch(step.action).accepted)
                GameWitnessStep.Work -> controller.step()
            }
        }
        check(controller.state.outcome == Outcome.WON)
        return level
    }
}
