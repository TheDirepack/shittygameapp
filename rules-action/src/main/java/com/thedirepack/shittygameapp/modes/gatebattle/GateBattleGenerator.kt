package com.thedirepack.shittygameapp.modes.gatebattle

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import java.util.Random

/**
 * Deterministic generator for `gate_battle` (version 1).
 *
 * Output depends only on `(id, version, seed, levelIndex)`; it uses a locally
 * seeded [Random], never platform-global randomness. All layouts are bounded
 * (track slots, pool size, wave count, defense, shot budget).
 *
 * Levels are built backwards from a known solution, never by naive shuffle:
 * 1. Pick the solution gates slot by slot, keeping the produced strength
 *    positive under the shared [GateMath] rules (the same helpers the
 *    controller uses), so caps and rounding are honored by construction.
 * 2. Build a bounded gate pool: the solution gates plus decoy gates
 *    (including harmful ones), so the scripted assignment matters.
 * 3. Tune each wave's finite defense so `ceil(defense / strength)` shots
 *    destroy it; the witness spends exactly that budget (plus an optional
 *    spare shot the win must tolerate).
 * 4. Emit a scripted action/tick witness and validate that it reaches a legal
 *    win through the real [GateBattleMode] controller before returning.
 */
class GateBattleGenerator : ModeLevelGenerator<GateBattleState, GateBattleAction> {

    override val id: String = "gate_battle"

    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<GateBattleState, GateBattleAction> {
        require(levelIndex >= 0) { "levelIndex must be non-negative, was $levelIndex" }
        repeat(MAX_ATTEMPTS) { attempt ->
            val rng = Random(rngSeed(seed, levelIndex, attempt))
            val prepared = buildLevel(rng, levelIndex) ?: return@repeat
            val level = GameLevel(
                gameId = id,
                rulesVersion = RULES_VERSION,
                generatorId = id,
                generatorVersion = version,
                seed = seed,
                levelIndex = levelIndex,
                initialState = prepared.state,
                witness = prepared.witness,
            )
            if (playsToVictory(level)) {
                return level
            }
        }
        error("gate_battle generation exhausted attempts for seed=$seed levelIndex=$levelIndex")
    }

    /** Immutable level payload handed to validation. */
    private data class PreparedLevel(
        val state: GateBattleState,
        val witness: List<GameWitnessStep<GateBattleAction>>,
    )

    private fun buildLevel(rng: Random, levelIndex: Int): PreparedLevel? {
        val trackSlots = TRACK_SLOT_MIN + rng.nextInt(TRACK_SLOT_RANGE)
        val baseStrength = BASE_STRENGTH_MIN + rng.nextInt(BASE_STRENGTH_RANGE)
        val cap = STRENGTH_CAP

        // 1. Solution gates: chosen forward with a positivity guard, so the
        //    produced strength is exact under the shared rule math.
        val solutionOps = mutableListOf<GateOperation>()
        var strength = baseStrength
        repeat(trackSlots) {
            val candidate = SOLUTION_CANDIDATES[rng.nextInt(SOLUTION_CANDIDATES.size)]
            val processed = GateMath.process(strength, GateDef(PROBE_ID, candidate), cap)
            val chosen = if (processed >= 1) candidate else SAFE_FALLBACK
            solutionOps += chosen
            strength = GateMath.process(strength, GateDef(PROBE_ID, chosen), cap)
        }
        if (strength < 1) return null

        // 2. Gate pool: solution gates first, then decoys. Ids are stable
        //    (g0, g1, ...) in pool order.
        val pool = mutableListOf<GateDef>()
        for (operation in solutionOps) {
            if (pool.none { it.operation == operation }) {
                pool += GateDef(id = "g${pool.size}", operation = operation)
            }
        }
        val poolTarget = pool.size + DECOY_MIN + rng.nextInt(DECOY_RANGE)
        for (operation in DECOY_CANDIDATES.shuffled(rng)) {
            if (pool.size >= poolTarget) break
            if (pool.none { it.operation == operation }) {
                pool += GateDef(id = "g${pool.size}", operation = operation)
            }
        }
        fun poolIdFor(operation: GateOperation): String? =
            pool.firstOrNull { it.operation == operation }?.id

        // 3. Waves: finite defense tuned so exactly `hits` shots of the
        //    produced strength destroy each wave, in attack order.
        val waveCount = 1 + (levelIndex % MAX_WAVES_PER_LEVEL)
        val defenses = mutableListOf<Int>()
        var shotsNeeded = 0
        repeat(waveCount) {
            val hits = 1 + rng.nextInt(MAX_HITS_PER_WAVE)
            val defense = strength * (hits - 1) + 1 + rng.nextInt(strength)
            defenses += defense
            shotsNeeded += hits
        }
        val shotsTotal = shotsNeeded + rng.nextInt(SPARE_SHOT_RANGE)

        val state = GateBattleState(
            availableGates = pool.toList(),
            trackSlots = trackSlots,
            assignedGates = List(trackSlots) { null },
            waveDefenses = defenses.toList(),
            shotsTotal = shotsTotal,
            shotsRemaining = shotsTotal,
            baseStrength = baseStrength,
            strengthCap = cap,
        )

        // 4. Witness: assign the solution gates, then alternate firing with
        //    ticks (the entrance frees after each tick) and finish with the
        //    ticks the last group needs to reach the exit.
        val witness = mutableListOf<GameWitnessStep<GateBattleAction>>()
        solutionOps.forEachIndexed { slot, operation ->
            val gateId = poolIdFor(operation) ?: return null
            witness += GameWitnessStep.Action(GateBattleAction.AssignGate(slot, gateId))
        }
        repeat(shotsNeeded) {
            witness += GameWitnessStep.Action(GateBattleAction.Fire)
            witness += GameWitnessStep.Work
        }
        repeat(trackSlots - 1) {
            witness += GameWitnessStep.Work
        }
        return PreparedLevel(state, witness.toList())
    }

    /** The witness must reach a legal win using the real controller only. */
    private fun playsToVictory(level: GameLevel<GateBattleState, GateBattleAction>): Boolean {
        val controller = GateBattleMode().create(level)
        for (witnessStep in level.witness) {
            when (witnessStep) {
                is GameWitnessStep.Action -> {
                    if (!controller.dispatch(witnessStep.action).accepted) return false
                }
                GameWitnessStep.Work -> controller.step()
            }
        }
        return controller.state.outcome == com.thedirepack.shittygameapp.core.Outcome.WON
    }

    private fun rngSeed(seed: Long, levelIndex: Int, attempt: Int): Long =
        seed * 1_000_003L + levelIndex * 7_919L + attempt * 104_729L + 1L

    private companion object {
        const val RULES_VERSION = 1
        const val MAX_ATTEMPTS = 8
        const val PROBE_ID = "probe"

        const val TRACK_SLOT_MIN = 2
        const val TRACK_SLOT_RANGE = 2
        const val BASE_STRENGTH_MIN = 1
        const val BASE_STRENGTH_RANGE = 2
        const val STRENGTH_CAP = 100
        const val DECOY_MIN = 1
        const val DECOY_RANGE = 2
        const val MAX_WAVES_PER_LEVEL = 3
        const val MAX_HITS_PER_WAVE = 2
        const val SPARE_SHOT_RANGE = 2

        /** Gates that can appear in a solution; all keep the strength positive. */
        val SOLUTION_CANDIDATES: List<GateOperation> = listOf(
            GateOperation.Multiply(2),
            GateOperation.Multiply(3),
            GateOperation.Add(1),
            GateOperation.Add(2),
            GateOperation.Add(3),
            GateOperation.Divide(2),
        )

        /** Always-safe replacement when a candidate would zero the strength. */
        val SAFE_FALLBACK: GateOperation = GateOperation.Add(1)

        /** Full catalog including harmful gates (negative deltas) used as decoys only. */
        val DECOY_CANDIDATES: List<GateOperation> = listOf(
            GateOperation.Multiply(2),
            GateOperation.Multiply(3),
            GateOperation.Add(1),
            GateOperation.Add(2),
            GateOperation.Add(3),
            GateOperation.Divide(2),
            GateOperation.Add(-1),
            GateOperation.Add(-2),
        )
    }
}
