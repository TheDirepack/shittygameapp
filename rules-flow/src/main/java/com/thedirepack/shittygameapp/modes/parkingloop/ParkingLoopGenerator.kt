package com.thedirepack.shittygameapp.modes.parkingloop

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import java.util.Random

/**
 * Deterministic generator for parking_loop.
 *
 * Algorithm: bounded layout parameters derived from (seed, levelIndex) pick the ring
 * size, palette size and car count; a local seeded RNG assigns car colors, splits each
 * color's demand over one or two ports, and places ports and entrances on distinct
 * slots (entrances never share a slot with a port). Per-color demand always equals the
 * per-color car supply, which the state's conservation invariant enforces, so the level
 * is winnable.
 *
 * The entry schedule/witness is produced by simulating the real rules with a fixed
 * dispatch policy — dispatch the accessible head car into the first free entrance
 * whenever one is free, otherwise tick — until the real rules report WON. A hard step
 * budget bounds generation; exceeding it fails the generation loudly.
 *
 * Determinism: the same (seed, levelIndex) always yields the same level. Randomness is
 * a local [Random] seeded by splitmix64 mixing of both values, never platform-global.
 */
class ParkingLoopGenerator : ModeLevelGenerator<ParkingLoopState, ParkingLoopAction> {
    override val id: String = GAME_ID
    override val version: Int = VERSION

    override fun generate(seed: Long, levelIndex: Int): GameLevel<ParkingLoopState, ParkingLoopAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val rng = Random(mixSeed(seed, levelIndex))

        val slotCount = 8 + 2 * (levelIndex % 3)
        val colorCount = 2 + (levelIndex % 3)
        val totalCars = 3 + (levelIndex % 4)

        val queue = List(totalCars) { index ->
            ParkingLoopCar(carId(index), 1 + rng.nextInt(colorCount))
        }
        val ports = buildPorts(queue, slotCount, rng)
        val entrances = buildEntrances(ports, slotCount, rng)
        val initialState = ParkingLoopState(
            slotCount = slotCount,
            entrances = entrances,
            ports = ports,
            ring = List(slotCount) { null },
            sourceQueue = queue,
        )
        val witness = buildWitness(initialState)
        return GameLevel(
            gameId = GAME_ID,
            rulesVersion = ParkingLoopMode.RULES_VERSION,
            generatorId = GAME_ID,
            generatorVersion = VERSION,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = witness,
        )
    }

    /** Splits each color's supply over one or two ports on distinct shuffled slots. */
    private fun buildPorts(
        queue: List<ParkingLoopCar>,
        slotCount: Int,
        rng: Random,
    ): List<ParkingLoopPort> {
        val supplyByColor = queue.groupingBy { it.color }.eachCount()
        val freeSlots = (0 until slotCount).shuffled(rng).iterator()
        val ports = mutableListOf<ParkingLoopPort>()
        for (color in supplyByColor.keys.sorted()) {
            val supply = supplyByColor.getValue(color)
            val portCount = 1 + rng.nextInt(minOf(2, supply))
            var remaining = supply
            for (portIndex in 0 until portCount) {
                val demand =
                    if (portIndex == portCount - 1) {
                        remaining
                    } else {
                        // Leave at least one unit of demand for every later port.
                        1 + rng.nextInt(remaining - (portCount - 1 - portIndex))
                    }
                check(freeSlots.hasNext()) { "not enough slots for ports" }
                ports += ParkingLoopPort(
                    id = "port-$color-$portIndex",
                    color = color,
                    slot = freeSlots.next(),
                    remainingDemand = demand,
                )
                remaining -= demand
            }
        }
        return ports
    }

    /** Picks two entrance slots from the slots no port occupies, in ascending order. */
    private fun buildEntrances(
        ports: List<ParkingLoopPort>,
        slotCount: Int,
        rng: Random,
    ): List<Int> {
        val occupied = ports.mapTo(HashSet()) { it.slot }
        val candidates = (0 until slotCount).filter { it !in occupied }.shuffled(rng)
        val entrances = candidates.take(ENTRANCE_COUNT).sorted()
        check(entrances.size == ENTRANCE_COUNT) { "not enough free slots for entrances" }
        return entrances
    }

    /**
     * Replays the fixed dispatch policy through the real rules until the state is WON,
     * recording every accepted dispatch and tick as witness steps. The budget bounds
     * the simulation; a violation fails generation instead of looping.
     */
    private fun buildWitness(initialState: ParkingLoopState): List<GameWitnessStep<ParkingLoopAction>> {
        val budget = 4 * initialState.slotCount * initialState.sourceQueue.size + 64
        val witness = mutableListOf<GameWitnessStep<ParkingLoopAction>>()
        var state = initialState
        var used = 0
        while (state.outcome == Outcome.RUNNING) {
            check(++used <= budget) { "witness simulation exceeded the step budget" }
            val head = state.sourceQueue.firstOrNull()
            val entrance = state.freeEntrances().firstOrNull()
            if (head != null && entrance != null) {
                val action = ParkingLoopAction.Dispatch(head.id, entrance)
                val result = ParkingLoopRules.dispatch(state, action)
                check(result.accepted) { "generator produced an illegal dispatch: $action" }
                state = result.state
                witness += GameWitnessStep.Action(action)
            } else {
                state = ParkingLoopRules.tick(state).state
                witness += GameWitnessStep.Work
            }
        }
        check(state.outcome == Outcome.WON) { "witness simulation did not end in a win" }
        return witness
    }

    private fun carId(index: Int): String = "car-$index"

    private fun mixSeed(seed: Long, levelIndex: Int): Long {
        // splitmix64 mixing; hex constants written as signed 64-bit literals.
        var z = seed + levelIndex.toLong() * -7046029254386353131L + -7046029254386353131L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    companion object {
        const val GAME_ID: String = "parking_loop"
        const val VERSION: Int = 1

        /** Number of entrance slots per generated ring. */
        const val ENTRANCE_COUNT: Int = 2
    }
}
