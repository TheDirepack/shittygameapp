package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.ModeState
import com.thedirepack.shittygameapp.core.Outcome

/**
 * Immutable snapshot of a node-capture game; everything needed to continue the run is carried
 * here, so restoring a state reproduces the exact future trajectory with no hidden runtime state.
 *
 * - [edges] is the fixed map topology (undirected, normalized, sorted, unique). The controller
 *   never mutates it; restored saves carry their own copy.
 * - [nodes] holds one entry per node with ids equal to list indices.
 * - [links] holds the active directed routes, sorted by (from, to). Each link's owner equals the
 *   current owner of its source node and each node holds at most
 *   [NODE_CAPTURE_MAX_OUTGOING_LINKS] outgoing links.
 * - [packets] holds the in-flight units, sorted by launch sequence, all with arrival ticks in the
 *   future (arrivalTick > tick).
 * - [tick] is the number of completed logical steps; the next step produces tick + 1.
 * - [nextPacketSeq] is the next launch-sequence value, preserved across restore so packet
 *   resolution order survives a save/load round trip.
 * - [movesMade] counts accepted player dispatches only (rival decisions do not count).
 *
 * [outcome] is stored, never recomputed during restore.
 */
data class NodeCaptureState(
    val edges: List<NodeCaptureEdge>,
    val nodes: List<NodeCaptureNode>,
    val links: List<NodeCaptureLink> = emptyList(),
    val packets: List<NodeCapturePacket> = emptyList(),
    val tick: Int = 0,
    val nextPacketSeq: Long = 1,
    val movesMade: Int = 0,
    override val outcome: Outcome = Outcome.RUNNING,
) : ModeState {
    init {
        require(nodes.isNotEmpty()) { "a map needs at least one node" }
        require(nodes.indices.all { nodes[it].id == it }) { "node ids must equal their list index" }

        require(edges.all { it.a < nodes.size && it.b < nodes.size }) { "edge endpoint out of range" }
        require(edges.zipWithNext().all { (a, b) -> a.a < b.a || (a.a == b.a && a.b < b.b) }) {
            "edges must be sorted and unique"
        }

        require(links.zipWithNext().all { (a, b) -> a.from < b.from || (a.from == b.from && a.to < b.to) }) {
            "links must be sorted and unique"
        }
        require(
            links.all { link ->
                link.from < nodes.size &&
                    link.to < nodes.size &&
                    edges.any { it.connects(link.from, link.to) } &&
                    link.owner == nodes[link.from].owner
            },
        ) { "each link must lie on a map edge and match its source owner" }
        require(
            links.groupingBy { it.from }.eachCount().values.all { it <= NODE_CAPTURE_MAX_OUTGOING_LINKS },
        ) { "outgoing link bound exceeded" }

        require(packets.zipWithNext().all { (a, b) -> a.seq < b.seq }) {
            "packets must be sorted by launch sequence"
        }
        require(
            packets.all { packet ->
                packet.seq < nextPacketSeq &&
                    packet.from < nodes.size &&
                    packet.to < nodes.size &&
                    edges.any { it.connects(packet.from, packet.to) } &&
                    packet.launchTick in 1..tick &&
                    packet.arrivalTick >= tick
            },
        ) { "packet violates map or timing invariants" }

        require(nextPacketSeq >= 1) { "next packet sequence must be at least 1" }
        require(tick >= 0) { "tick must not be negative" }
        require(movesMade >= 0) { "movesMade must not be negative" }
    }

    /** The node with the given id; ids equal list indices. */
    fun node(id: Int): NodeCaptureNode = nodes[id]
}
