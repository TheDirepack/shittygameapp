package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.Outcome

/** The result of one logical tick of the fixed-step engine. */
data class NodeCaptureTick(
    val state: NodeCaptureState,
    val changes: List<NodeCaptureChange>,
)

/**
 * Pure rule helpers and the fixed-step tick engine, shared by the controller, the rival and the
 * generator. Every function is deterministic and side-effect free.
 */
object NodeCaptureRules {

    /** True when [tick] is a production/launch pulse for a node of this cadence. */
    fun isCadenceTick(tick: Int, productionCadence: Int): Boolean =
        tick % productionCadence == 0

    /** True when the map allows a directed link between [from] and [to] in either direction. */
    fun hasEdge(state: NodeCaptureState, from: Int, to: Int): Boolean =
        state.edges.any { it.connects(from, to) }

    fun hasLink(state: NodeCaptureState, from: Int, to: Int): Boolean =
        state.links.any { it.from == from && it.to == to }

    fun outgoingLinkCount(state: NodeCaptureState, nodeId: Int): Int =
        state.links.count { it.from == nodeId }

    /**
     * Returns the rejection code for creating a route from [from] to [to] on behalf of [owner],
     * or null when the action is legal. Check order: UNKNOWN_NODE, SELF_LINK, SOURCE_NOT_OWNED,
     * LINK_NOT_ADJACENT, LINK_EXISTS, LINK_SLOTS_FULL.
     */
    fun launchRejection(
        state: NodeCaptureState,
        from: Int,
        to: Int,
        owner: NodeCaptureOwner,
    ): String? {
        if (from !in state.nodes.indices || to !in state.nodes.indices) {
            return NODE_CAPTURE_REJECTION_UNKNOWN_NODE
        }
        if (from == to) return NODE_CAPTURE_REJECTION_SELF_LINK
        if (state.nodes[from].owner != owner) return NODE_CAPTURE_REJECTION_SOURCE_NOT_OWNED
        if (!hasEdge(state, from, to)) return NODE_CAPTURE_REJECTION_LINK_NOT_ADJACENT
        if (hasLink(state, from, to)) return NODE_CAPTURE_REJECTION_LINK_EXISTS
        if (outgoingLinkCount(state, from) >= NODE_CAPTURE_MAX_OUTGOING_LINKS) {
            return NODE_CAPTURE_REJECTION_LINK_SLOTS_FULL
        }
        return null
    }

    /**
     * Returns the rejection code for removing the route from [from] to [to] on behalf of [owner],
     * or null when legal. Check order: UNKNOWN_NODE, SELF_LINK, LINK_NOT_FOUND, NOT_YOUR_LINK.
     */
    fun cancelRejection(
        state: NodeCaptureState,
        from: Int,
        to: Int,
        owner: NodeCaptureOwner,
    ): String? {
        if (from !in state.nodes.indices || to !in state.nodes.indices) {
            return NODE_CAPTURE_REJECTION_UNKNOWN_NODE
        }
        if (from == to) return NODE_CAPTURE_REJECTION_SELF_LINK
        val link = state.links.find { it.from == from && it.to == to }
            ?: return NODE_CAPTURE_REJECTION_LINK_NOT_FOUND
        if (link.owner != owner) return NODE_CAPTURE_REJECTION_NOT_YOUR_LINK
        return null
    }

    /** Inserts [link] keeping the (from, to) sort order required by [NodeCaptureState]. */
    fun withLink(links: List<NodeCaptureLink>, link: NodeCaptureLink): List<NodeCaptureLink> =
        (links + link).sortedWith(compareBy({ it.from }, { it.to }))

    /** Removes every link with the given endpoints, keeping the sort order. */
    fun withoutLink(links: List<NodeCaptureLink>, from: Int, to: Int): List<NodeCaptureLink> =
        links.filterNot { it.from == from && it.to == to }

    /**
     * Resolves one arrival against its target node. Friendly packets reinforce to cap (overflow
     * absorbed). Hostile packets subtract one unit; exactly zero neutralizes an owned node; a
     * hostile packet at strength zero captures the node for the packet owner with the arriving
     * unit as the new garrison. Owner changes (NEUTRALIZED/CAPTURED) imply that the caller must
     * clear the target's outgoing links.
     */
    fun applyArrival(
        node: NodeCaptureNode,
        packet: NodeCapturePacket,
    ): Pair<NodeCaptureNode, NodeCaptureArrivalResult> {
        if (packet.owner == node.owner) {
            if (node.strength >= node.capacity) {
                return node to NodeCaptureArrivalResult.ABSORBED_AT_CAP
            }
            return node.copy(strength = node.strength + 1) to NodeCaptureArrivalResult.REINFORCED
        }
        if (node.strength == 0) {
            return node.copy(owner = packet.owner, strength = 1) to NodeCaptureArrivalResult.CAPTURED
        }
        val weakened = node.strength - 1
        return if (weakened == 0) {
            node.copy(owner = NodeCaptureOwner.NEUTRAL, strength = 0) to
                NodeCaptureArrivalResult.NEUTRALIZED
        } else {
            node.copy(strength = weakened) to NodeCaptureArrivalResult.WEAKENED
        }
    }

    /**
     * Terminal condition. The player wins when every node is player-owned and no rival packets
     * remain in flight; the mirror image loses. Win is checked first, so it takes precedence
     * whenever both sides' conditions could hold at once. Links need no check: they always match
     * their source owner, so a side with no nodes also has no links.
     */
    fun evaluateOutcome(
        nodes: List<NodeCaptureNode>,
        packets: List<NodeCapturePacket>,
    ): Outcome {
        val playerOwnsAll = nodes.all { it.owner == NodeCaptureOwner.PLAYER }
        val rivalOwnsAll = nodes.all { it.owner == NodeCaptureOwner.RIVAL }
        val rivalPacketsInFlight = packets.any { it.owner == NodeCaptureOwner.RIVAL }
        val playerPacketsInFlight = packets.any { it.owner == NodeCaptureOwner.PLAYER }
        return when {
            playerOwnsAll && !rivalPacketsInFlight -> Outcome.WON
            rivalOwnsAll && !playerPacketsInFlight -> Outcome.LOST
            else -> Outcome.RUNNING
        }
    }

    /** True when every node is reachable from node 0 along undirected map edges (union-find). */
    fun isConnected(state: NodeCaptureState): Boolean {
        if (state.nodes.isEmpty()) return false
        val parent = IntArray(state.nodes.size) { it }
        fun find(x: Int): Int {
            var current = x
            while (parent[current] != current) current = parent[current]
            return current
        }
        for (edge in state.edges) {
            val rootA = find(edge.a)
            val rootB = find(edge.b)
            if (rootA != rootB) parent[rootA] = rootB
        }
        val root = find(0)
        return state.nodes.indices.all { find(it) == root }
    }

    /**
     * One fixed step of the engine on a RUNNING state. Pipeline order, all stable:
     *
     * 1. tick' = tick + 1 ([NodeCaptureChange.TickAdvanced])
     * 2. production: nodes in id order; owned nodes with tick' % cadence == 0 gain one unit while
     *    below capacity ([NodeCaptureChange.NodeProduced])
     * 3. launches: links in (from, to) order; when the source's cadence aligns and its (updated)
     *    strength is greater than one, the link launches one unit with the next launch-sequence
     *    value ([NodeCaptureChange.PacketLaunched]); sequential checks, so one source drains down
     *    to strength one and stops
     * 4. rival decision: [rivalDecision] is invoked once on the post-launch state when the
     *    controller schedules a decision; a returned action is validated with the same rules used
     *    for dispatch and skipped when illegal ([NodeCaptureChange.LinkCreated]/
     *    [NodeCaptureChange.LinkRemoved] with byRival = true)
     * 5. arrivals: packets with arrivalTick == tick', resolved in launch-sequence order
     *    ([NodeCaptureChange.PacketArrived]); owner changes clear the target's outgoing links
     * 6. outcome evaluation, appended last ([NodeCaptureChange.OutcomeDecided]) when decided
     */
    fun advance(
        state: NodeCaptureState,
        rivalDecision: (NodeCaptureState) -> NodeCaptureAction? = { null },
    ): NodeCaptureTick {
        check(state.outcome == Outcome.RUNNING) { "advance requires a RUNNING state" }
        val changes = mutableListOf<NodeCaptureChange>()
        val nextTick = state.tick + 1
        changes += NodeCaptureChange.TickAdvanced(nextTick)

        var nodes = state.nodes
        var links = state.links
        var packets = state.packets
        var nextSeq = state.nextPacketSeq

        for (node in nodes) {
            val produces = node.owner != NodeCaptureOwner.NEUTRAL &&
                isCadenceTick(nextTick, node.productionCadence) &&
                node.strength < node.capacity
            if (produces) {
                val grown = node.copy(strength = node.strength + 1)
                changes += NodeCaptureChange.NodeProduced(node.id, nextTick, grown.strength)
                nodes = nodes.replacing(grown)
            }
        }

        for (link in state.links) {
            val source = nodes[link.from]
            if (!isCadenceTick(nextTick, source.productionCadence)) continue
            if (source.strength <= 1) continue
            val packet = NodeCapturePacket(
                seq = nextSeq,
                from = link.from,
                to = link.to,
                owner = link.owner,
                launchTick = nextTick,
                arrivalTick = nextTick + NODE_CAPTURE_TRAVEL_TICKS,
            )
            nextSeq += 1
            packets = packets + packet
            nodes = nodes.replacing(source.copy(strength = source.strength - 1))
            changes += NodeCaptureChange.PacketLaunched(packet)
        }

        if (nextTick % NODE_CAPTURE_RIVAL_DECISION_TICKS == 0) {
            val midState = state.copy(
                nodes = nodes,
                links = links,
                // A completed-tick snapshot never contains packets already due at that tick.
                // Arrival resolution below still uses the separate, unfiltered packet list.
                packets = packets.filter { it.arrivalTick > nextTick },
                nextPacketSeq = nextSeq,
                tick = nextTick,
            )
            when (val rivalAction = rivalDecision(midState)) {
                is NodeCaptureAction.Launch -> {
                    if (launchRejection(midState, rivalAction.from, rivalAction.to, NodeCaptureOwner.RIVAL) == null) {
                        links = withLink(links, NodeCaptureLink(rivalAction.from, rivalAction.to, NodeCaptureOwner.RIVAL))
                        changes += NodeCaptureChange.LinkCreated(
                            rivalAction.from,
                            rivalAction.to,
                            NodeCaptureOwner.RIVAL,
                            byRival = true,
                        )
                    }
                }
                is NodeCaptureAction.CancelLink -> {
                    if (cancelRejection(midState, rivalAction.from, rivalAction.to, NodeCaptureOwner.RIVAL) == null) {
                        links = withoutLink(links, rivalAction.from, rivalAction.to)
                        changes += NodeCaptureChange.LinkRemoved(
                            rivalAction.from,
                            rivalAction.to,
                            byRival = true,
                        )
                    }
                }
                null -> Unit
            }
        }

        val (arriving, remaining) = packets.partition { it.arrivalTick == nextTick }
        packets = remaining
        for (packet in arriving) {
            val target = nodes[packet.to]
            val (updated, result) = applyArrival(target, packet)
            var cleared: List<NodeCaptureLink> = emptyList()
            if (result == NodeCaptureArrivalResult.NEUTRALIZED ||
                result == NodeCaptureArrivalResult.CAPTURED
            ) {
                val (kept, removed) = links.partition { it.from != packet.to }
                cleared = removed
                links = kept
            }
            nodes = nodes.replacing(updated)
            changes += NodeCaptureChange.PacketArrived(packet, result, clearedOutgoingLinks = cleared)
        }

        val outcome = evaluateOutcome(nodes, packets)
        if (outcome != Outcome.RUNNING) changes += NodeCaptureChange.OutcomeDecided(outcome)
        val next = state.copy(
            nodes = nodes,
            links = links,
            packets = packets,
            nextPacketSeq = nextSeq,
            tick = nextTick,
            outcome = outcome,
        )
        return NodeCaptureTick(next, changes)
    }

    private fun List<NodeCaptureNode>.replacing(updated: NodeCaptureNode): List<NodeCaptureNode> =
        toMutableList().also { it[updated.id] = updated }
}
