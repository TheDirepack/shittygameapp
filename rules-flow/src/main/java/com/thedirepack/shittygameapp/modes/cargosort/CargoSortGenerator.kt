package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import java.lang.Math.floorMod
import java.util.Random

/** One maximal same-color stretch of supply dealt to a source queue. */
private data class CargoSortRun(val color: Int, val size: Int)

/**
 * Deterministic generator for cargo_sort.
 *
 * Algorithm: pick bounded level parameters (loop 8..12, batch cap 2..3, 2..3 colors and
 * sources), split each color's 3..6-box supply into one or two same-color runs, deal the
 * seeded-shuffled runs round-robin to the sources, and lay out entrances and receivers on
 * the loop with a seeded bounded search. The search requires receivers outside every
 * source's loading zone (the `maxBatchSize - 1` slots behind an entrance), so any batch a
 * source can ever release fits without touching a receiver slot; a deterministic
 * contiguous layout is the always-feasible fallback.
 *
 * The witness is produced by driving the real controller with a round-robin release
 * policy: attempt the next loaded source, and when the loading zone is blocked, advance
 * the loop one tick and retry. Per-color conservation (demand == supply, enforced as a
 * state invariant) guarantees every released box keeps matching demand, so the policy
 * always drains to a win within a bounded number of iterations, which is checked.
 *
 * Determinism: the same (seed, levelIndex) always yields the same level. Randomness is a
 * local [Random] seeded from a splitmix64-style mix of both, never platform-global.
 */
class CargoSortGenerator : ModeLevelGenerator<CargoSortState, CargoSortAction> {
    override val id: String = "cargo_sort"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<CargoSortState, CargoSortAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val rng = Random(mixSeed(seed, levelIndex))

        val loopSize = 8 + rng.nextInt(5)
        val maxBatchSize = 2 + rng.nextInt(2)
        val colorCount = 2 + rng.nextInt(2)
        val sourceCount = 2 + rng.nextInt(2)

        val queues = buildQueues(rng, colorCount, sourceCount)
        val supplyByColor = IntArray(colorCount + 1)
        queues.forEach { queue -> queue.forEach { color -> supplyByColor[color]++ } }

        val layout = chooseLayout(rng, loopSize, sourceCount, colorCount, maxBatchSize)
        val receiverColors = (1..colorCount).shuffled(rng)

        val initialState = CargoSortState(
            loopSize = loopSize,
            maxBatchSize = maxBatchSize,
            loop = List(loopSize) { null },
            sources = layout.entrances.mapIndexed { index, entrance ->
                CargoSortSource(id = "source-${index + 1}", entranceSlot = entrance, queue = queues[index])
            },
            receivers = layout.receiverSlots.mapIndexed { index, slot ->
                val color = receiverColors[index]
                CargoSortReceiver(
                    id = "receiver-${index + 1}",
                    slot = slot,
                    color = color,
                    demand = supplyByColor[color],
                )
            },
        )

        val witness = buildWitness(seed, levelIndex, initialState)
        return GameLevel(
            gameId = id,
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = witness,
        )
    }

    /**
     * Per-color supply of 3..6 boxes split into one or two same-color runs, shuffled, and
     * dealt round-robin to [sourceCount] source queues. Enough runs are produced that
     * every source receives at least one run, so no source starts drained.
     */
    private fun buildQueues(rng: Random, colorCount: Int, sourceCount: Int): List<List<Int>> {
        val runs = ArrayList<CargoSortRun>()
        for (color in 1..colorCount) {
            val total = 3 + rng.nextInt(4)
            val parts = 1 + rng.nextInt(2)
            if (parts == 1) {
                runs += CargoSortRun(color, total)
            } else {
                val first = 1 + rng.nextInt(total - 1)
                runs += CargoSortRun(color, first)
                runs += CargoSortRun(color, total - first)
            }
        }
        var guard = 0
        while (runs.size < sourceCount && guard++ < 16) {
            val index = runs.indexOfFirst { it.size >= 2 }
            check(index >= 0) { "cannot split runs to cover every source" }
            val run = runs.removeAt(index)
            val first = 1 + rng.nextInt(run.size - 1)
            runs.add(index, CargoSortRun(run.color, first))
            runs.add(index + 1, CargoSortRun(run.color, run.size - first))
        }
        runs.shuffle(rng)
        val queues = List(sourceCount) { ArrayList<Int>() }
        runs.forEachIndexed { index, run -> repeat(run.size) { queues[index % sourceCount] += run.color } }
        return queues
    }

    /**
     * Entrance and receiver slot assignment with receivers outside every loading zone.
     * Tries seeded random placements first and falls back to a contiguous layout, which
     * is feasible whenever loopSize >= sources + receivers + maxBatchSize - 1 — always
     * true for the parameter ranges above.
     */
    private fun chooseLayout(
        rng: Random,
        loopSize: Int,
        sourceCount: Int,
        receiverCount: Int,
        maxBatchSize: Int,
    ): CargoSortLayout {
        repeat(LAYOUT_ATTEMPTS) {
            val order = (0 until loopSize).shuffled(rng)
            val entrances = order.take(sourceCount)
            val forbidden = HashSet<Int>()
            for (entrance in entrances) {
                for (behind in 1 until maxBatchSize) {
                    forbidden += floorMod(entrance - behind, loopSize)
                }
            }
            val candidates = order.drop(sourceCount).filterNot { it in forbidden }
            if (candidates.size >= receiverCount) {
                return CargoSortLayout(entrances.sorted(), candidates.take(receiverCount).sorted())
            }
        }
        check(loopSize >= sourceCount + receiverCount + maxBatchSize - 1) {
            "contiguous fallback layout is infeasible for loopSize $loopSize"
        }
        return CargoSortLayout(
            entrances = (0 until sourceCount).toList(),
            receiverSlots = (sourceCount until sourceCount + receiverCount).toList(),
        )
    }

    /**
     * Drives the real controller with a round-robin release policy and records every
     * accepted action and tick as the witness. Only the two expected rejections can
     * occur: ENTRANCE_BLOCKED (retry after one tick) — anything else is a generation bug
     * and fails the generation.
     */
    private fun buildWitness(
        seed: Long,
        levelIndex: Int,
        initialState: CargoSortState,
    ): List<GameWitnessStep<CargoSortAction>> {
        val preliminaryLevel = GameLevel<CargoSortState, CargoSortAction>(
            gameId = id,
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = emptyList(),
        )
        val controller = CargoSortMode().create(preliminaryLevel, null)
        val witness = ArrayList<GameWitnessStep<CargoSortAction>>()
        var cursor = 0
        var iterations = 0
        while (controller.state.outcome == Outcome.RUNNING) {
            check(++iterations <= WITNESS_ITERATION_LIMIT) {
                "cargo_sort witness simulation exceeded $WITNESS_ITERATION_LIMIT iterations " +
                    "for seed $seed level $levelIndex"
            }
            val sources = controller.state.sources
            var chosenIndex = -1
            for (offset in sources.indices) {
                val index = (cursor + offset) % sources.size
                if (sources[index].queue.isNotEmpty()) {
                    chosenIndex = index
                    break
                }
            }
            if (chosenIndex == -1) {
                // All queues drained; keep rotating until the loop empties into receivers.
                controller.step()
                witness += GameWitnessStep.Work
                continue
            }
            cursor = chosenIndex + 1
            val sourceId = sources[chosenIndex].id
            when (val decision = CargoSortRules.decideRelease(controller.state, sourceId)) {
                is CargoSortRules.ReleaseDecision.Ready -> {
                    val result = controller.dispatch(CargoSortAction.Release(sourceId))
                    check(result.accepted) { "cargo_sort generator release was rejected: $decision" }
                    witness += GameWitnessStep.Action(CargoSortAction.Release(sourceId))
                }
                is CargoSortRules.ReleaseDecision.Blocked -> {
                    check(decision.code == CargoSortRejection.ENTRANCE_BLOCKED) {
                        "cargo_sort generator hit unexpected block ${decision.code} for $sourceId " +
                            "seed $seed level $levelIndex"
                    }
                    controller.step()
                    witness += GameWitnessStep.Work
                }
            }
        }
        check(controller.state.outcome == Outcome.WON) { "cargo_sort witness simulation did not win" }
        return witness
    }

    private fun mixSeed(seed: Long, levelIndex: Int): Long {
        // splitmix64 mixing; hex constants written as signed 64-bit literals.
        var z = seed + levelIndex.toLong() * -7046029254386353131L + -7046029254386353131L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    private data class CargoSortLayout(val entrances: List<Int>, val receiverSlots: List<Int>)

    private companion object {
        const val LAYOUT_ATTEMPTS = 64
        const val WITNESS_ITERATION_LIMIT = 10_000
    }
}
