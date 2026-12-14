package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.ModeLevelGenerator
import com.thedirepack.shittygameapp.core.Outcome
import java.util.Random

/** Upper bound on witness length (player actions + work steps) for one generated level. */
const val NODE_CAPTURE_WITNESS_STEP_BOUND = 2000

// Level tuning. The player base is deliberately the stronger economy so the greedy witness
// policy below wins every generated map against the deterministic rival; the generator proves
// this by replaying the witness through the real controller before emitting the level.
private const val PLAYER_BASE_STRENGTH = 10
private const val PLAYER_BASE_CAPACITY = 15
private const val PLAYER_BASE_CADENCE = 1
private const val RIVAL_BASE_STRENGTH = 2
private const val RIVAL_BASE_CAPACITY = 8
private const val RIVAL_BASE_CADENCE = 7
private const val NEUTRAL_MAX_STRENGTH = 2
private const val NEUTRAL_MIN_CAPACITY = 6
private const val NEUTRAL_CAPACITY_RANGE = 3
private const val NEUTRAL_MIN_CADENCE = 4
private const val NEUTRAL_CADENCE_RANGE = 3
private const val MIN_NODES = 6
private const val MAX_NODES = 9
private const val MAX_EXTRA_EDGES = 2

/**
 * Deterministic generator for node-capture levels.
 *
 * Map: pick a node count in 6..9, place one player base (strength 10, cap 15, cadence 1) and one
 * rival base (strength 2, cap 8, cadence 7) at seeded positions, fill the rest with neutral nodes
 * (strength 0..2, cap 6..8, cadence 4..6). Build a connected topology from a random spanning tree
 * plus up to two extra edges. The initial state holds no links and no packets.
 *
 * Witness: the level is finite (the player must conquer every node), so the generator provides an
 * action/work witness. A deterministic greedy policy — create a route from the strongest player
 * source with a free slot toward the weakest non-player node it may legally link, otherwise pass
 * a work step — is replayed through the real [NodeCaptureController] (rival included) and the
 * recorded action/work sequence is emitted. Finite puzzle witnesses therefore reach a legal win
 * using the real controller by construction; generation fails loudly if the bound is exceeded.
 *
 * Determinism: the same (seed, levelIndex) always yields the same level. Randomness is a local
 * [Random] seeded from a splitmix64-style mix of both, never platform-global.
 */
class NodeCaptureGenerator : ModeLevelGenerator<NodeCaptureState, NodeCaptureAction> {
    override val id: String = "node_capture"
    override val version: Int = 1

    override fun generate(seed: Long, levelIndex: Int): GameLevel<NodeCaptureState, NodeCaptureAction> {
        require(levelIndex >= 0) { "levelIndex must be >= 0" }
        val rng = Random(mixSeed(seed, levelIndex))
        val minNodesForLevel = (MIN_NODES + (levelIndex / 3).coerceAtMost(2)).coerceAtMost(MAX_NODES)
        val maxNodesForLevel = (minNodesForLevel + 2).coerceAtMost(MAX_NODES + 1)
        val nodeCount = minNodesForLevel + rng.nextInt(maxNodesForLevel - minNodesForLevel + 1)
        val rivalStrength = RIVAL_BASE_STRENGTH + (levelIndex / 3).coerceAtMost(2)
        val rivalCadence = (RIVAL_BASE_CADENCE - (levelIndex / 6).coerceAtMost(1)).coerceAtLeast(6)
        val neutralMaxStrength = NEUTRAL_MAX_STRENGTH + (levelIndex / 4).coerceAtMost(1)
        val playerBaseId = rng.nextInt(nodeCount)
        var rivalBaseId = rng.nextInt(nodeCount)
        if (rivalBaseId == playerBaseId) rivalBaseId = (playerBaseId + 1) % nodeCount

        val nodes = List(nodeCount) { id ->
            when (id) {
                playerBaseId -> NodeCaptureNode(
                    id,
                    NodeCaptureOwner.PLAYER,
                    PLAYER_BASE_STRENGTH,
                    PLAYER_BASE_CAPACITY,
                    PLAYER_BASE_CADENCE,
                )
                rivalBaseId -> NodeCaptureNode(
                    id,
                    NodeCaptureOwner.RIVAL,
                    rivalStrength,
                    RIVAL_BASE_CAPACITY,
                    rivalCadence,
                )
                else -> NodeCaptureNode(
                    id,
                    NodeCaptureOwner.NEUTRAL,
                    strength = rng.nextInt(neutralMaxStrength + 1),
                    capacity = NEUTRAL_MIN_CAPACITY + rng.nextInt(NEUTRAL_CAPACITY_RANGE),
                    productionCadence = NEUTRAL_MIN_CADENCE + rng.nextInt(NEUTRAL_CADENCE_RANGE),
                )
            }
        }
        val topology = buildConnectedEdges(nodeCount, rng)
        val neutralAccess = nodes
            .filter { it.owner == NodeCaptureOwner.NEUTRAL }
            .map { NodeCaptureEdge.of(playerBaseId, it.id) }
        val edges = (topology + neutralAccess)
            .distinct()
            .sortedWith(compareBy({ it.a }, { it.b }))
        val initialState = NodeCaptureState(
            edges = edges,
            nodes = nodes,
            links = emptyList(),
            packets = emptyList(),
            tick = 0,
            nextPacketSeq = 1,
            movesMade = 0,
            outcome = Outcome.RUNNING,
        )
        check(NodeCaptureRules.isConnected(initialState)) {
            "generator produced a disconnected map (seed=$seed, levelIndex=$levelIndex)"
        }
        val provisional: GameLevel<NodeCaptureState, NodeCaptureAction> = GameLevel(
            gameId = id,
            rulesVersion = 1,
            generatorId = id,
            generatorVersion = version,
            seed = seed,
            levelIndex = levelIndex,
            initialState = initialState,
            witness = emptyList(),
        )
        val witness = buildWitness(seed, levelIndex, provisional)
        return provisional.copy(witness = witness)
    }

    private fun buildConnectedEdges(nodeCount: Int, rng: Random): List<NodeCaptureEdge> {
        val edges = LinkedHashSet<NodeCaptureEdge>()
        val order = (0 until nodeCount).shuffled(rng)
        for (i in 1 until order.size) {
            val attach = order[rng.nextInt(i)]
            edges += NodeCaptureEdge.of(order[i], attach)
        }
        val extraTarget = edges.size + rng.nextInt(MAX_EXTRA_EDGES + 1)
        var guard = 0
        while (edges.size < extraTarget && guard++ < 200) {
            val a = rng.nextInt(nodeCount)
            val b = rng.nextInt(nodeCount)
            if (a != b) edges += NodeCaptureEdge.of(a, b)
        }
        return edges.sortedWith(compareBy({ it.a }, { it.b }))
    }

    private fun buildWitness(
        seed: Long,
        levelIndex: Int,
        provisional: GameLevel<NodeCaptureState, NodeCaptureAction>,
    ): List<GameWitnessStep<NodeCaptureAction>> {
        val controller = NodeCaptureController(provisional)
        val witness = mutableListOf<GameWitnessStep<NodeCaptureAction>>()
        while (controller.state.outcome == Outcome.RUNNING &&
            witness.size < NODE_CAPTURE_WITNESS_STEP_BOUND
        ) {
            val launch = greedyLaunch(controller.state)
            if (launch != null) {
                val result = controller.dispatch(launch)
                check(result.accepted) {
                    "greedy witness action rejected (seed=$seed, levelIndex=$levelIndex): $launch"
                }
                witness += GameWitnessStep.Action(launch)
            } else {
                controller.step()
                witness += GameWitnessStep.Work
            }
        }
        check(controller.state.outcome == Outcome.WON) {
            "generator failed to produce a winning witness within " +
                "$NODE_CAPTURE_WITNESS_STEP_BOUND entries (seed=$seed, levelIndex=$levelIndex, state=${controller.state})"
        }
        return witness
    }

    /**
     * Greedy witness policy: the strongest player source with a free slot (ties by lower id)
     * linking the weakest non-player node it may legally reach along a map edge (ties by lower
     * id). Null when no legal offensive route exists; work steps then let packets fly.
     */
    private fun greedyLaunch(state: NodeCaptureState): NodeCaptureAction? {
        val sources = state.nodes
            .filter {
                it.owner == NodeCaptureOwner.PLAYER &&
                    it.strength >= 3 &&
                    NodeCaptureRules.outgoingLinkCount(state, it.id) < NODE_CAPTURE_MAX_OUTGOING_LINKS
            }
            .sortedWith(compareByDescending<NodeCaptureNode> { it.strength }.thenBy { it.id })
        val targets = state.nodes
            .filter { it.owner != NodeCaptureOwner.PLAYER }
            .sortedWith(
                compareBy<NodeCaptureNode> {
                    if (it.owner == NodeCaptureOwner.RIVAL) 0 else 1
                }.thenBy { it.strength }.thenBy { it.id },
            )
        for (source in sources) {
            for (target in targets) {
                if (target.id == source.id) continue
                if (NodeCaptureRules.launchRejection(state, source.id, target.id, NodeCaptureOwner.PLAYER) == null) {
                    return NodeCaptureAction.Launch(source.id, target.id)
                }
            }
        }

        // Stop feeding friendly nodes when their production is needed to capture the rest.
        // Cancellation never recalls packets, so this also drains already-launched work legally.
        val redundant = state.links
            .filter { link ->
                link.owner == NodeCaptureOwner.PLAYER &&
                    state.nodes[link.from].strength <= 1 &&
                    state.nodes[link.to].owner == NodeCaptureOwner.PLAYER
            }
            .sortedWith(compareBy({ state.nodes[it.from].strength }, { it.from }, { it.to }))
            .firstOrNull()
        return redundant?.let { NodeCaptureAction.CancelLink(it.from, it.to) }
    }

    /**
     * Splitmix64-style mix of the seed and level index. The constants are the usual 64-bit mix
     * primes written as signed decimals (0x9E3779B97F4A7C15, 0xBF58476D1CE4E5B9, 0x94D049BB133111EB).
     */
    private fun mixSeed(seed: Long, levelIndex: Int): Long {
        var z = seed + levelIndex.toLong() * -7046029254386353131L + -7046029254386353131L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }
}
