package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeCaptureRulesTest {

    private fun node(
        id: Int,
        owner: NodeCaptureOwner,
        strength: Int,
        capacity: Int = 10,
        cadence: Int = 4,
    ) = NodeCaptureNode(id, owner, strength, capacity, cadence)

    /** Complete map on four nodes: edges (0,1), (0,2), (0,3), (1,2), (1,3), (2,3). */
    private fun completeState(
        nodes: List<NodeCaptureNode> = listOf(
            node(0, NodeCaptureOwner.PLAYER, 5),
            node(1, NodeCaptureOwner.RIVAL, 3),
            node(2, NodeCaptureOwner.NEUTRAL, 2),
            node(3, NodeCaptureOwner.NEUTRAL, 0),
        ),
        links: List<NodeCaptureLink> = emptyList(),
        packets: List<NodeCapturePacket> = emptyList(),
        tick: Int = 0,
        nextPacketSeq: Long = 1,
    ) = NodeCaptureState(
        edges = listOf(
            NodeCaptureEdge.of(0, 1), NodeCaptureEdge.of(0, 2), NodeCaptureEdge.of(0, 3),
            NodeCaptureEdge.of(1, 2), NodeCaptureEdge.of(1, 3), NodeCaptureEdge.of(2, 3),
        ),
        nodes = nodes,
        links = links,
        packets = packets,
        tick = tick,
        nextPacketSeq = nextPacketSeq,
    )

    @Test
    fun `cadence alignment is a modulo check`() {
        assertTrue(NodeCaptureRules.isCadenceTick(6, 3))
        assertFalse(NodeCaptureRules.isCadenceTick(5, 3))
        assertTrue(NodeCaptureRules.isCadenceTick(1, 1))
    }

    @Test
    fun `launch validation checks in documented order`() {
        val state = completeState()
        assertEquals(
            NODE_CAPTURE_REJECTION_UNKNOWN_NODE,
            NodeCaptureRules.launchRejection(state, 0, 9, NodeCaptureOwner.PLAYER),
        )
        assertEquals(
            NODE_CAPTURE_REJECTION_SELF_LINK,
            NodeCaptureRules.launchRejection(state, 0, 0, NodeCaptureOwner.PLAYER),
        )
        assertEquals(
            NODE_CAPTURE_REJECTION_SOURCE_NOT_OWNED,
            NodeCaptureRules.launchRejection(state, 1, 2, NodeCaptureOwner.PLAYER),
        )
        val linked = state.copy(links = listOf(NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)))
        assertEquals(
            NODE_CAPTURE_REJECTION_LINK_EXISTS,
            NodeCaptureRules.launchRejection(linked, 0, 2, NodeCaptureOwner.PLAYER),
        )
        val full = state.copy(
            edges = (state.edges + NodeCaptureEdge.of(0, 4)).sortedWith(compareBy({ it.a }, { it.b })),
            nodes = state.nodes + node(4, NodeCaptureOwner.NEUTRAL, 0),
            links = listOf(
                NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 3, NodeCaptureOwner.PLAYER),
            ),
        )
        assertEquals(
            NODE_CAPTURE_REJECTION_LINK_SLOTS_FULL,
            NodeCaptureRules.launchRejection(full, 0, 4, NodeCaptureOwner.PLAYER),
        )
        assertNull(NodeCaptureRules.launchRejection(state, 0, 2, NodeCaptureOwner.PLAYER))
    }

    @Test
    fun `launch requires a map edge in either direction`() {
        val sparse = NodeCaptureState(
            edges = listOf(NodeCaptureEdge.of(0, 1), NodeCaptureEdge.of(1, 2), NodeCaptureEdge.of(2, 3)),
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.NEUTRAL, 2),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.RIVAL, 3),
            ),
        )
        assertEquals(
            NODE_CAPTURE_REJECTION_LINK_NOT_ADJACENT,
            NodeCaptureRules.launchRejection(sparse, 0, 3, NodeCaptureOwner.PLAYER),
        )
        assertNull(NodeCaptureRules.launchRejection(sparse, 0, 1, NodeCaptureOwner.PLAYER))
        // Direction does not matter for adjacency, only ownership does.
        assertEquals(
            NODE_CAPTURE_REJECTION_SOURCE_NOT_OWNED,
            NodeCaptureRules.launchRejection(sparse, 2, 1, NodeCaptureOwner.RIVAL),
        )
        assertNull(NodeCaptureRules.launchRejection(sparse, 3, 2, NodeCaptureOwner.RIVAL))
    }

    @Test
    fun `cancel validation checks in documented order`() {
        var state = completeState(links = listOf(NodeCaptureLink(1, 2, NodeCaptureOwner.RIVAL)))
        assertEquals(
            NODE_CAPTURE_REJECTION_UNKNOWN_NODE,
            NodeCaptureRules.cancelRejection(state, 0, -1, NodeCaptureOwner.PLAYER),
        )
        assertEquals(
            NODE_CAPTURE_REJECTION_SELF_LINK,
            NodeCaptureRules.cancelRejection(state, 0, 0, NodeCaptureOwner.PLAYER),
        )
        assertEquals(
            NODE_CAPTURE_REJECTION_LINK_NOT_FOUND,
            NodeCaptureRules.cancelRejection(state, 0, 2, NodeCaptureOwner.PLAYER),
        )
        assertEquals(
            NODE_CAPTURE_REJECTION_NOT_YOUR_LINK,
            NodeCaptureRules.cancelRejection(state, 1, 2, NodeCaptureOwner.PLAYER),
        )
        assertNull(NodeCaptureRules.cancelRejection(state, 1, 2, NodeCaptureOwner.RIVAL))
        state = state.copy(links = NodeCaptureRules.withLink(state.links, NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)))
        assertNull(NodeCaptureRules.cancelRejection(state, 0, 2, NodeCaptureOwner.PLAYER))
    }

    @Test
    fun `withLink keeps (from, to) sort order and withoutLink removes exactly one`() {
        val links = listOf(NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER))
        val inserted = NodeCaptureRules.withLink(links, NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER))
        assertEquals(
            listOf(
                NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
            ),
            inserted,
        )
        val removed = NodeCaptureRules.withoutLink(inserted, 0, 1)
        assertEquals(listOf(NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)), removed)
        assertEquals(inserted, NodeCaptureRules.withoutLink(inserted, 3, 1))
    }

    @Test
    fun `friendly arrivals reinforce to cap and absorb overflow`() {
        val target = node(2, NodeCaptureOwner.PLAYER, 2, capacity = 4)
        val packet = NodeCapturePacket(1, 0, 2, NodeCaptureOwner.PLAYER, 1, 4)
        val (reinforced, result) = NodeCaptureRules.applyArrival(target, packet)
        assertEquals(NodeCaptureArrivalResult.REINFORCED, result)
        assertEquals(3, reinforced.strength)
        val atCap = target.copy(strength = 4)
        val (unchanged, absorbed) = NodeCaptureRules.applyArrival(atCap, packet)
        assertEquals(NodeCaptureArrivalResult.ABSORBED_AT_CAP, absorbed)
        assertEquals(4, unchanged.strength)
        assertEquals(NodeCaptureOwner.PLAYER, unchanged.owner)
    }

    @Test
    fun `hostile arrivals weaken neutralize and capture`() {
        val owned = node(2, NodeCaptureOwner.PLAYER, 3)
        val packet = NodeCapturePacket(1, 1, 2, NodeCaptureOwner.RIVAL, 1, 4)
        val (weakened, weakenResult) = NodeCaptureRules.applyArrival(owned, packet)
        assertEquals(NodeCaptureArrivalResult.WEAKENED, weakenResult)
        assertEquals(2, weakened.strength)
        assertEquals(NodeCaptureOwner.PLAYER, weakened.owner)

        val (neutralized, neutralResult) = NodeCaptureRules.applyArrival(owned.copy(strength = 1), packet)
        assertEquals(NodeCaptureArrivalResult.NEUTRALIZED, neutralResult)
        assertEquals(0, neutralized.strength)
        assertEquals(NodeCaptureOwner.NEUTRAL, neutralized.owner)

        val (captured, captureResult) = NodeCaptureRules.applyArrival(neutralized, packet)
        assertEquals(NodeCaptureArrivalResult.CAPTURED, captureResult)
        assertEquals(1, captured.strength)
        assertEquals(NodeCaptureOwner.RIVAL, captured.owner)
    }

    @Test
    fun `hostile arrival into a neutral node with strength still weakens it`() {
        val neutral = node(2, NodeCaptureOwner.NEUTRAL, 2)
        val packet = NodeCapturePacket(1, 0, 2, NodeCaptureOwner.PLAYER, 1, 4)
        val (weakened, result) = NodeCaptureRules.applyArrival(neutral, packet)
        assertEquals(NodeCaptureArrivalResult.WEAKENED, result)
        assertEquals(1, weakened.strength)
        assertEquals(NodeCaptureOwner.NEUTRAL, weakened.owner)
    }

    @Test
    fun `outcome requires a side to own everything with no hostile packets in flight`() {
        val playerAll = listOf(
            node(0, NodeCaptureOwner.PLAYER, 5),
            node(1, NodeCaptureOwner.PLAYER, 3),
        )
        val rivalAll = listOf(
            node(0, NodeCaptureOwner.RIVAL, 5),
            node(1, NodeCaptureOwner.RIVAL, 3),
        )
        fun rivalPacket(seq: Long) = NodeCapturePacket(seq, 0, 1, NodeCaptureOwner.RIVAL, 1, 4)
        fun playerPacket(seq: Long) = NodeCapturePacket(seq, 1, 0, NodeCaptureOwner.PLAYER, 1, 4)

        assertEquals(Outcome.WON, NodeCaptureRules.evaluateOutcome(playerAll, emptyList()))
        assertEquals(Outcome.RUNNING, NodeCaptureRules.evaluateOutcome(playerAll, listOf(rivalPacket(1))))
        assertEquals(Outcome.LOST, NodeCaptureRules.evaluateOutcome(rivalAll, emptyList()))
        assertEquals(Outcome.RUNNING, NodeCaptureRules.evaluateOutcome(rivalAll, listOf(playerPacket(1))))
        val mixed = listOf(node(0, NodeCaptureOwner.PLAYER, 5), node(1, NodeCaptureOwner.RIVAL, 3))
        assertEquals(Outcome.RUNNING, NodeCaptureRules.evaluateOutcome(mixed, emptyList()))
    }

    @Test
    fun `connectivity is checked over undirected edges`() {
        assertTrue(NodeCaptureRules.isConnected(completeState()))
        val disconnected = NodeCaptureState(
            edges = listOf(NodeCaptureEdge.of(0, 1), NodeCaptureEdge.of(2, 3)),
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 0),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
        )
        assertFalse(NodeCaptureRules.isConnected(disconnected))
    }

    @Test
    fun `advance emits TickAdvanced first and increments the tick`() {
        val tick = NodeCaptureRules.advance(completeState())
        assertEquals(1, tick.state.tick)
        assertEquals(NodeCaptureChange.TickAdvanced(1), tick.changes.first())
        assertEquals(Outcome.RUNNING, tick.state.outcome)
    }

    @Test
    fun `advance refuses terminal states`() {
        val terminal = completeState().copy(outcome = Outcome.WON)
        assertThrows(IllegalStateException::class.java) { NodeCaptureRules.advance(terminal) }
    }

    @Test
    fun `production respects cadence and never fires for neutral nodes`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5, capacity = 10, cadence = 2),
                node(1, NodeCaptureOwner.RIVAL, 3, capacity = 8, cadence = 5),
                node(2, NodeCaptureOwner.NEUTRAL, 2, capacity = 8, cadence = 1),
                node(3, NodeCaptureOwner.NEUTRAL, 0, capacity = 8, cadence = 1),
            ),
        )
        var current = state
        // Expected producing node per tick; neutral nodes have cadence 1 but must never produce.
        val expected = mapOf(2 to 0, 4 to 0, 5 to 1, 6 to 0)
        for (i in 1..6) {
            val tick = NodeCaptureRules.advance(current)
            current = tick.state
            val produced = tick.changes.filterIsInstance<NodeCaptureChange.NodeProduced>()
            val expectedNode = expected[i]
            if (expectedNode == null) {
                assertTrue("tick $i must not produce", produced.isEmpty())
            } else {
                assertEquals("tick $i must produce exactly once", 1, produced.size)
                assertEquals(expectedNode, produced[0].nodeId)
            }
        }
        assertEquals(8, current.nodes[0].strength)
        assertEquals(4, current.nodes[1].strength)
        assertEquals(2, current.nodes[2].strength)
        assertEquals(0, current.nodes[3].strength)
    }

    @Test
    fun `production cap stops growth entirely`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 10, capacity = 10, cadence = 2),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
        )
        var current = state
        for (i in 1..5) {
            val tick = NodeCaptureRules.advance(current)
            current = tick.state
            assertTrue(
                "capped node must not produce",
                tick.changes.none { it is NodeCaptureChange.NodeProduced && it.nodeId == 0 },
            )
        }
        assertEquals(10, current.nodes[0].strength)
    }

    @Test
    fun `links launch on the source cadence only while strength is greater than one`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 4, capacity = 10, cadence = 2),
                node(1, NodeCaptureOwner.RIVAL, 3, capacity = 8, cadence = 5),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            links = listOf(
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 3, NodeCaptureOwner.PLAYER),
            ),
        )
        var current = state
        var launches = 0
        for (i in 1..4) {
            val tick = NodeCaptureRules.advance(current)
            current = tick.state
            launches += tick.changes.filterIsInstance<NodeCaptureChange.PacketLaunched>().size
        }
        // Tick 2: production 4->5, both links launch (5->4->3). Tick 4: production 3->4, both
        // links launch (4->3->2). Four launches in total; strength never reached one.
        assertEquals(4, launches)
        assertEquals(2, current.nodes[0].strength)
        assertEquals(5L, current.nextPacketSeq)
        assertEquals(4, current.packets.size)
    }

    @Test
    fun `sequential launch checks drain a source and stop at strength one`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 3, capacity = 10, cadence = 2),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            links = listOf(
                NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 3, NodeCaptureOwner.PLAYER),
            ),
        )
        val tick = NodeCaptureRules.advance(state.copy(tick = 1)) // nextTick = 2, cadence tick
        val launched = tick.changes.filterIsInstance<NodeCaptureChange.PacketLaunched>()
        // Production 3->4; link (0,1) launches -> 3; (0,2) launches -> 2; (0,3) launches -> 1.
        assertEquals(3, launched.size)
        assertEquals(listOf(1L, 2L, 3L), launched.map { it.packet.seq })
        assertEquals(1, tick.state.nodes[0].strength)
    }

    @Test
    fun `a strength-one capped node never launches even when a link exists`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 1, capacity = 1, cadence = 2),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            links = listOf(NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)),
        )
        var current = state
        for (i in 1..6) {
            val tick = NodeCaptureRules.advance(current)
            current = tick.state
            assertTrue(tick.changes.filterIsInstance<NodeCaptureChange.PacketLaunched>().isEmpty())
        }
        assertEquals(1, current.nodes[0].strength)
    }

    @Test
    fun `packets carry deterministic sequence launch and arrival ticks`() {
        val state = completeState(links = listOf(NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)))
        val tick = NodeCaptureRules.advance(state.copy(tick = 3))
        val launched = tick.changes.filterIsInstance<NodeCaptureChange.PacketLaunched>()
        assertEquals(4, tick.state.tick)
        assertEquals(1, launched.size)
        val packet = launched[0].packet
        assertEquals(1L, packet.seq)
        assertEquals(4, packet.launchTick)
        assertEquals(4 + NODE_CAPTURE_TRAVEL_TICKS, packet.arrivalTick)
        assertEquals(NodeCaptureOwner.PLAYER, packet.owner)
    }

    @Test
    fun `illegal rival decisions from the callback are skipped without mutation`() {
        var calls = 0
        val quiet = NodeCaptureRules.advance(completeState()) { _ ->
            calls++
            null
        }
        assertEquals(0, calls) // nextTick 1 is not a decision tick
        assertEquals(1, quiet.state.tick)
        val state = completeState().copy(tick = 3)
        val tick = NodeCaptureRules.advance(state) { _ ->
            calls++
            // Illegal for the rival: source 0 is player-owned.
            NodeCaptureAction.Launch(0, 2)
        }
        assertEquals(1, calls) // nextTick 4 is a decision tick
        assertTrue(tick.state.links.isEmpty())
        assertTrue(tick.changes.none { it is NodeCaptureChange.LinkCreated })
    }
}
