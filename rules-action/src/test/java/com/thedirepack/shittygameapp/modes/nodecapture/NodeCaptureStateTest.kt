package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NodeCaptureStateTest {

    private fun node(
        id: Int,
        owner: NodeCaptureOwner = NodeCaptureOwner.NEUTRAL,
        strength: Int = 2,
        capacity: Int = 8,
        cadence: Int = 4,
    ) = NodeCaptureNode(id, owner, strength, capacity, cadence)

    private fun validState(
        edges: List<NodeCaptureEdge> = listOf(NodeCaptureEdge.of(0, 1)),
        nodes: List<NodeCaptureNode> = listOf(
            node(0, NodeCaptureOwner.PLAYER, 4),
            node(1, NodeCaptureOwner.RIVAL, 2),
        ),
        links: List<NodeCaptureLink> = emptyList(),
        packets: List<NodeCapturePacket> = emptyList(),
        tick: Int = 0,
        nextPacketSeq: Long = 1,
        movesMade: Int = 0,
        outcome: Outcome = Outcome.RUNNING,
    ) = NodeCaptureState(edges, nodes, links, packets, tick, nextPacketSeq, movesMade, outcome)

    @Test
    fun `valid state with links and packets builds`() {
        val state = validState(
            links = listOf(NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER)),
            packets = listOf(
                NodeCapturePacket(1, 0, 1, NodeCaptureOwner.PLAYER, launchTick = 4, arrivalTick = 7),
            ),
            tick = 5,
            nextPacketSeq = 2,
            movesMade = 1,
        )
        assertEquals(Outcome.RUNNING, state.outcome)
        assertEquals(1, state.links.size)
        assertEquals(1, state.packets.size)
    }

    @Test
    fun `node ids must equal their list index`() {
        assertThrows(IllegalArgumentException::class.java) {
            validState(nodes = listOf(node(0), node(2)))
        }
    }

    @Test
    fun `empty node list is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { validState(nodes = emptyList()) }
    }

    @Test
    fun `owned nodes cannot hold zero strength but neutral nodes can`() {
        assertThrows(IllegalArgumentException::class.java) {
            node(0, NodeCaptureOwner.PLAYER, strength = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            node(0, NodeCaptureOwner.RIVAL, strength = 0)
        }
        NodeCaptureNode(0, NodeCaptureOwner.NEUTRAL, strength = 0, capacity = 4, productionCadence = 2)
    }

    @Test
    fun `strength above capacity is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            node(0, strength = 9, capacity = 8)
        }
    }

    @Test
    fun `non-positive capacity and cadence are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { node(0, capacity = 0) }
        assertThrows(IllegalArgumentException::class.java) { node(0, cadence = 0) }
    }

    @Test
    fun `edge factory normalizes endpoints and rejects self edges`() {
        assertEquals(NodeCaptureEdge(1, 2), NodeCaptureEdge.of(2, 1))
        assertThrows(IllegalArgumentException::class.java) { NodeCaptureEdge.of(3, 3) }
        assertThrows(IllegalArgumentException::class.java) { NodeCaptureEdge(2, 1) }
    }

    @Test
    fun `unsorted or duplicate edges are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            validState(edges = listOf(NodeCaptureEdge.of(1, 2), NodeCaptureEdge.of(0, 1)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            validState(edges = listOf(NodeCaptureEdge.of(0, 1), NodeCaptureEdge.of(0, 1)))
        }
    }

    @Test
    fun `links must be sorted unique on a map edge and owned by the source owner`() {
        val state = validState(
            edges = listOf(NodeCaptureEdge.of(0, 1), NodeCaptureEdge.of(0, 2), NodeCaptureEdge.of(1, 2)),
            nodes = listOf(node(0, NodeCaptureOwner.PLAYER, 4), node(1, NodeCaptureOwner.RIVAL, 2), node(2)),
        )
        // Unsorted.
        assertThrows(IllegalArgumentException::class.java) {
            state.copy(links = listOf(NodeCaptureLink(1, 0, NodeCaptureOwner.RIVAL), NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)))
        }
        // Missing edge (no 0-3 edge; also out of range).
        assertThrows(IllegalArgumentException::class.java) {
            state.copy(links = listOf(NodeCaptureLink(0, 3, NodeCaptureOwner.PLAYER)))
        }
        // Owner mismatch: source 1 is RIVAL but the link claims PLAYER.
        assertThrows(IllegalArgumentException::class.java) {
            state.copy(links = listOf(NodeCaptureLink(1, 2, NodeCaptureOwner.PLAYER)))
        }
    }

    @Test
    fun `outgoing link bound is enforced in state validation`() {
        val edges = listOf(
            NodeCaptureEdge.of(0, 1), NodeCaptureEdge.of(0, 2), NodeCaptureEdge.of(0, 3),
            NodeCaptureEdge.of(1, 2), NodeCaptureEdge.of(1, 3), NodeCaptureEdge.of(2, 3),
        )
        val nodes = listOf(
            node(0, NodeCaptureOwner.PLAYER, 8),
            node(1, NodeCaptureOwner.RIVAL, 3),
            node(2),
            node(3),
        )
        val links = listOf(
            NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER),
            NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
            NodeCaptureLink(0, 3, NodeCaptureOwner.PLAYER),
        )
        val state = validState(edges = edges, nodes = nodes, links = links)
        assertEquals(3, state.links.size)
        val overfull = links + NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)
        assertThrows(IllegalArgumentException::class.java) {
            validState(edges = edges, nodes = nodes, links = overfull)
        }
    }

    @Test
    fun `packets must be sequence-ordered unique and time-consistent`() {
        val base = validState(
            edges = listOf(NodeCaptureEdge.of(0, 1)),
            nodes = listOf(node(0, NodeCaptureOwner.PLAYER, 4), node(1, NodeCaptureOwner.RIVAL, 2)),
            tick = 5,
        )
        fun packet(seq: Long) =
            NodeCapturePacket(seq, 0, 1, NodeCaptureOwner.PLAYER, launchTick = 5, arrivalTick = 8)

        // Stale arrival (already resolved at tick 5).
        assertThrows(IllegalArgumentException::class.java) {
            base.copy(packets = listOf(NodeCapturePacket(1, 0, 1, NodeCaptureOwner.PLAYER, 2, 5)))
        }
        // Launch tick before the first possible tick.
        assertThrows(IllegalArgumentException::class.java) {
            base.copy(packets = listOf(NodeCapturePacket(1, 0, 1, NodeCaptureOwner.PLAYER, 0, 3)))
        }
        // Unsorted sequence.
        assertThrows(IllegalArgumentException::class.java) {
            base.copy(packets = listOf(packet(2), packet(1)))
        }
        // Sequence not below the next-sequence counter.
        assertThrows(IllegalArgumentException::class.java) {
            base.copy(nextPacketSeq = 1, packets = listOf(packet(1)))
        }
        // Neutral packet owner.
        assertThrows(IllegalArgumentException::class.java) {
            base.copy(packets = listOf(NodeCapturePacket(1, 0, 1, NodeCaptureOwner.NEUTRAL, 5, 8)))
        }
        // Wrong travel time.
        assertThrows(IllegalArgumentException::class.java) {
            base.copy(packets = listOf(NodeCapturePacket(1, 0, 1, NodeCaptureOwner.PLAYER, 5, 6)))
        }
    }

    @Test
    fun `negative tick moves or next sequence is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { validState(tick = -1) }
        assertThrows(IllegalArgumentException::class.java) { validState(movesMade = -1) }
        assertThrows(IllegalArgumentException::class.java) { validState(nextPacketSeq = 0) }
    }
}
