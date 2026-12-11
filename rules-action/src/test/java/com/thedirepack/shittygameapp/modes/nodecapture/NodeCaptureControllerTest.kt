package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeCaptureControllerTest {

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
        movesMade: Int = 0,
        outcome: Outcome = Outcome.RUNNING,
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
        movesMade = movesMade,
        outcome = outcome,
    )

    private fun level(initial: NodeCaptureState) = GameLevel<NodeCaptureState, NodeCaptureAction>(
        gameId = "node_capture",
        rulesVersion = 1,
        generatorId = "node_capture",
        generatorVersion = 1,
        seed = 42L,
        levelIndex = 0,
        initialState = initial,
        witness = emptyList(),
    )

    private fun controller(initial: NodeCaptureState) =
        if (initial.outcome == Outcome.RUNNING) {
            NodeCaptureMode().create(level(initial))
        } else {
            NodeCaptureMode().create(level(initial.copy(outcome = Outcome.RUNNING)), initial)
        }

    private fun apply(
        witnessStep: GameWitnessStep<NodeCaptureAction>,
        controller: NodeCaptureController,
    ) {
        when (witnessStep) {
            is GameWitnessStep.Action -> {
                val result = controller.dispatch(witnessStep.action)
                assertTrue("witness action must be accepted: ${witnessStep.action}", result.accepted)
            }
            GameWitnessStep.Work -> controller.step()
        }
    }

    @Test
    fun `mode exposes stable id rules version and controller wiring`() {
        val mode = NodeCaptureMode()
        assertEquals("node_capture", mode.id)
        assertEquals(1, mode.rulesVersion)
        val created = mode.create(level(completeState()))
        assertEquals("node_capture", created.level.gameId)
        assertEquals(1, created.level.rulesVersion)
        assertEquals("node_capture", created.level.generatorId)
    }

    @Test
    fun `accepted launches add sorted links and count moves`() {
        val controller = controller(completeState())
        val first = controller.dispatch(NodeCaptureAction.Launch(0, 2))
        assertTrue(first.accepted)
        assertEquals(listOf(NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)), first.state.links)
        val second = controller.dispatch(NodeCaptureAction.Launch(0, 1))
        assertTrue(second.accepted)
        assertEquals(
            listOf(
                NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
            ),
            second.state.links,
        )
        assertEquals(2, second.state.movesMade)
    }

    @Test
    fun `every launch rejection is reported atomically`() {
        val linked = completeState(
            nodes = completeState().nodes + node(4, NodeCaptureOwner.NEUTRAL, 0),
            links = listOf(
                NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 3, NodeCaptureOwner.PLAYER),
            ),
        ).copy(
            edges = (completeState().edges + NodeCaptureEdge.of(0, 4))
                .sortedWith(compareBy({ it.a }, { it.b })),
        )
        val controller = controller(linked)
        val cases = listOf(
            NodeCaptureAction.Launch(0, 9) to NODE_CAPTURE_REJECTION_UNKNOWN_NODE,
            NodeCaptureAction.Launch(-1, 2) to NODE_CAPTURE_REJECTION_UNKNOWN_NODE,
            NodeCaptureAction.Launch(0, 0) to NODE_CAPTURE_REJECTION_SELF_LINK,
            NodeCaptureAction.Launch(1, 2) to NODE_CAPTURE_REJECTION_SOURCE_NOT_OWNED,
            NodeCaptureAction.Launch(0, 2) to NODE_CAPTURE_REJECTION_LINK_EXISTS,
            NodeCaptureAction.Launch(0, 4) to NODE_CAPTURE_REJECTION_LINK_SLOTS_FULL,
        )
        for ((action, expectedCode) in cases) {
            val before = controller.state
            val result = controller.dispatch(action)
            assertEquals("code for $action", expectedCode, result.rejectionCode)
            assertEquals(false, result.accepted)
            assertSame("state must not move for $action", before, result.state)
        }
    }

    @Test
    fun `accepted cancels remove only the requested link`() {
        val state = completeState(
            links = listOf(
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(1, 3, NodeCaptureOwner.RIVAL),
            ),
        )
        val controller = controller(state)
        val result = controller.dispatch(NodeCaptureAction.CancelLink(0, 2))
        assertTrue(result.accepted)
        assertEquals(listOf(NodeCaptureLink(1, 3, NodeCaptureOwner.RIVAL)), result.state.links)
        assertEquals(1, result.state.movesMade)
    }

    @Test
    fun `every cancel rejection is reported atomically`() {
        val state = completeState(
            links = listOf(
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(1, 3, NodeCaptureOwner.RIVAL),
            ),
        )
        val controller = controller(state)
        val cases = listOf(
            NodeCaptureAction.CancelLink(0, 9) to NODE_CAPTURE_REJECTION_UNKNOWN_NODE,
            NodeCaptureAction.CancelLink(0, 0) to NODE_CAPTURE_REJECTION_SELF_LINK,
            NodeCaptureAction.CancelLink(0, 1) to NODE_CAPTURE_REJECTION_LINK_NOT_FOUND,
            NodeCaptureAction.CancelLink(1, 3) to NODE_CAPTURE_REJECTION_NOT_YOUR_LINK,
        )
        for ((action, expectedCode) in cases) {
            val before = controller.state
            val result = controller.dispatch(action)
            assertEquals("code for $action", expectedCode, result.rejectionCode)
            assertEquals(false, result.accepted)
            assertSame("state must not move for $action", before, result.state)
        }
    }

    @Test
    fun `production and launches follow the fixed pipeline order`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 4, capacity = 10, cadence = 2),
                node(1, NodeCaptureOwner.RIVAL, 3, capacity = 8, cadence = 5),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            links = listOf(NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)),
        )
        val controller = controller(state)
        // Tick 1: no cadence.
        val tick1 = controller.step()
        assertEquals(listOf<NodeCaptureChange>(NodeCaptureChange.TickAdvanced(1)), tick1.changes)
        // Tick 2: production first (4->5), then launch (5->4).
        val tick2 = controller.step()
        assertEquals(2, tick2.state.tick)
        assertEquals(
            listOf<NodeCaptureChange>(
                NodeCaptureChange.TickAdvanced(2),
                NodeCaptureChange.NodeProduced(0, 2, 5),
                NodeCaptureChange.PacketLaunched(
                    NodeCapturePacket(1, 0, 2, NodeCaptureOwner.PLAYER, 2, 5),
                ),
            ),
            tick2.changes,
        )
        assertEquals(4, tick2.state.nodes[0].strength)
    }

    @Test
    fun `simultaneous arrivals resolve in launch sequence order`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.PLAYER, 1, capacity = 3, cadence = 100),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            packets = listOf(
                NodeCapturePacket(1, 0, 2, NodeCaptureOwner.PLAYER, 5, 8),
                NodeCapturePacket(2, 1, 2, NodeCaptureOwner.RIVAL, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 3,
        )
        val controller = controller(state)
        val arrivals = ArrayList<NodeCaptureChange.PacketArrived>()
        repeat(3) { arrivals += controller.step().changes.filterIsInstance<NodeCaptureChange.PacketArrived>() }
        assertEquals(8, controller.state.tick)
        // Sequence 1 (friendly) reinforces to 2, then sequence 2 (hostile) weakens back to 1.
        assertEquals(1, controller.state.nodes[2].strength)
        assertEquals(NodeCaptureOwner.PLAYER, controller.state.nodes[2].owner)
        assertTrue(controller.state.packets.isEmpty())
        assertEquals(2, arrivals.size)
        assertEquals(1L, arrivals[0].packet.seq)
        assertEquals(NodeCaptureArrivalResult.REINFORCED, arrivals[0].result)
        assertEquals(2L, arrivals[1].packet.seq)
        assertEquals(NodeCaptureArrivalResult.WEAKENED, arrivals[1].result)
    }

    @Test
    fun `sequence order decides the final owner when a neutral node is contested`() {
        // A capped strength-one player node: the friendly packet is absorbed (order 1) and the
        // hostile packet then neutralizes the node. Reversing the order would instead capture it
        // for the player, so the final owner proves sequence-ordered resolution.
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.PLAYER, 1, capacity = 1),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            packets = listOf(
                NodeCapturePacket(1, 0, 2, NodeCaptureOwner.PLAYER, 5, 8),
                NodeCapturePacket(2, 1, 2, NodeCaptureOwner.RIVAL, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 3,
        )
        val controller = controller(state)
        repeat(3) { controller.step() }
        assertEquals(NodeCaptureOwner.NEUTRAL, controller.state.nodes[2].owner)
        assertEquals(0, controller.state.nodes[2].strength)
    }

    @Test
    fun `canceling a route does not recall in-flight packets`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
        )
        val controller = controller(state)
        assertTrue(controller.dispatch(NodeCaptureAction.Launch(0, 2)).accepted)
        controller.step() // tick 1: quiet
        val tick2 = controller.step() // tick 2: quiet
        controller.step() // tick 3: quiet
        val tick4 = controller.step() // tick 4: cadence, packet launched
        val launched = tick4.changes.filterIsInstance<NodeCaptureChange.PacketLaunched>().single()
        assertEquals(0, launched.packet.from)
        assertTrue(controller.dispatch(NodeCaptureAction.CancelLink(0, 2)).accepted)
        assertEquals(2, controller.state.movesMade)
        val arrivals = ArrayList<NodeCaptureChange.PacketArrived>()
        for (i in 5..8) {
            val tick = controller.step()
            assertTrue(
                "no launches from the canceled route",
                tick.changes.none { it is NodeCaptureChange.PacketLaunched && it.packet.from == 0 },
            )
            arrivals += tick.changes.filterIsInstance<NodeCaptureChange.PacketArrived>()
        }
        val arrived = arrivals.single { it.packet.seq == launched.packet.seq }
        assertEquals(7, arrived.packet.arrivalTick)
        assertEquals(NodeCaptureArrivalResult.WEAKENED, arrived.result)
        assertEquals(1, controller.state.nodes[2].strength)
        assertTrue(controller.state.links.none { it.from == 0 })
    }

    @Test
    fun `losing a source clears its outgoing links but packets already launched survive`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 1, capacity = 6, cadence = 4),
                node(1, NodeCaptureOwner.RIVAL, 3, capacity = 8, cadence = 5),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            links = listOf(
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(1, 3, NodeCaptureOwner.RIVAL),
            ),
            packets = listOf(
                NodeCapturePacket(1, 1, 0, NodeCaptureOwner.RIVAL, 3, 6),
                NodeCapturePacket(2, 1, 0, NodeCaptureOwner.RIVAL, 3, 6),
                NodeCapturePacket(3, 0, 2, NodeCaptureOwner.PLAYER, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 4,
        )
        val controller = controller(state)
        val tick6 = controller.step()
        assertEquals(6, tick6.state.tick)
        val arrivals = tick6.changes.filterIsInstance<NodeCaptureChange.PacketArrived>()
        assertEquals(2, arrivals.size)
        assertEquals(NodeCaptureArrivalResult.NEUTRALIZED, arrivals[0].result)
        assertEquals(listOf(NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)), arrivals[0].clearedOutgoingLinks)
        assertEquals(NodeCaptureArrivalResult.CAPTURED, arrivals[1].result)
        assertEquals(NodeCaptureOwner.RIVAL, tick6.state.nodes[0].owner)
        assertEquals(1, tick6.state.nodes[0].strength)
        assertEquals(listOf(NodeCaptureLink(1, 3, NodeCaptureOwner.RIVAL)), tick6.state.links)
        // The player packet launched by the now-lost source still flies and resolves at tick 8.
        var survived: NodeCaptureChange.PacketArrived? = null
        repeat(2) {
            survived = controller.step().changes.filterIsInstance<NodeCaptureChange.PacketArrived>()
                .firstOrNull { it.packet.seq == 3L } ?: survived
        }
        assertTrue(survived != null)
        assertEquals(NodeCaptureArrivalResult.WEAKENED, survived!!.result)
        assertEquals(1, controller.state.nodes[2].strength)
    }

    @Test
    fun `the last rival packet in flight gates the final-packet victory`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.PLAYER, 3, capacity = 8, cadence = 5),
                node(2, NodeCaptureOwner.PLAYER, 2),
                node(3, NodeCaptureOwner.PLAYER, 1),
            ),
            packets = listOf(
                NodeCapturePacket(1, 1, 0, NodeCaptureOwner.RIVAL, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 2,
        )
        val controller = controller(state)
        controller.step() // tick 6
        controller.step() // tick 7
        assertEquals(Outcome.RUNNING, controller.state.outcome)
        val tick8 = controller.step() // tick 8: last rival packet resolves
        assertEquals(Outcome.WON, tick8.state.outcome)
        assertEquals(
            NodeCaptureChange.OutcomeDecided(Outcome.WON),
            tick8.changes.last(),
        )
        assertEquals(Outcome.WON, controller.state.outcome)
    }

    @Test
    fun `the last player packet in flight gates the final-packet loss`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.RIVAL, 5),
                node(1, NodeCaptureOwner.RIVAL, 3, capacity = 8, cadence = 5),
                node(2, NodeCaptureOwner.RIVAL, 2),
                node(3, NodeCaptureOwner.RIVAL, 1),
            ),
            packets = listOf(
                NodeCapturePacket(1, 0, 1, NodeCaptureOwner.PLAYER, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 2,
        )
        val controller = controller(state)
        controller.step() // tick 6
        controller.step() // tick 7
        assertEquals(Outcome.RUNNING, controller.state.outcome)
        val tick8 = controller.step()
        assertEquals(Outcome.LOST, tick8.state.outcome)
        assertEquals(NodeCaptureChange.OutcomeDecided(Outcome.LOST), tick8.changes.last())
    }

    @Test
    fun `terminal states reject gameplay actions and step is a no-op`() {
        val won = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.PLAYER, 3),
                node(2, NodeCaptureOwner.PLAYER, 2),
                node(3, NodeCaptureOwner.PLAYER, 1),
            ),
            outcome = Outcome.WON,
        )
        val wonController = controller(won)
        for (action in listOf(NodeCaptureAction.Launch(0, 1), NodeCaptureAction.CancelLink(0, 1))) {
            val result = wonController.dispatch(action)
            assertEquals(false, result.accepted)
            assertEquals(NODE_CAPTURE_REJECTION_GAME_FINISHED, result.rejectionCode)
            assertSame(wonController.state, result.state)
        }
        val wonStep = wonController.step()
        assertEquals(0, wonStep.changes.size)
        assertSame(wonController.state, wonStep.state)
        assertEquals(won.tick, wonController.state.tick)

        val lost = won.copy(
            nodes = won.nodes.map { it.copy(owner = NodeCaptureOwner.RIVAL) },
            outcome = Outcome.LOST,
        )
        val lostController = controller(lost)
        val lostResult = lostController.dispatch(NodeCaptureAction.Launch(0, 1))
        assertEquals(NODE_CAPTURE_REJECTION_GAME_FINISHED, lostResult.rejectionCode)
        assertSame(lostController.state, lostResult.state)
        assertEquals(0, lostController.step().changes.size)
    }

    @Test
    fun `restore never recomputes a terminal outcome`() {
        // Deliberately contradictory restored state: every node is player-owned but the saved
        // outcome is LOST. The controller must keep the saved outcome verbatim.
        val restored = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.PLAYER, 3),
                node(2, NodeCaptureOwner.PLAYER, 2),
                node(3, NodeCaptureOwner.PLAYER, 1),
            ),
            tick = 3,
            outcome = Outcome.LOST,
        )
        val controller = controller(completeState())
        val restoredController = NodeCaptureMode().create(level(completeState()), restoredState = restored)
        assertSame(restored, restoredController.state)
        assertEquals(Outcome.LOST, restoredController.state.outcome)
        assertEquals(
            NODE_CAPTURE_REJECTION_GAME_FINISHED,
            restoredController.dispatch(NodeCaptureAction.Launch(0, 1)).rejectionCode,
        )
        assertEquals(0, restoredController.step().changes.size)
        assertEquals(3, restoredController.state.tick)
        assertTrue(controller.state !== restoredController.state)
    }

    @Test
    fun `restore preserves an in-progress game exactly across the whole remaining witness`() {
        val generated = NodeCaptureGenerator().generate(seed = 11L, levelIndex = 0)
        val original = NodeCaptureMode().create(generated)
        for (step in generated.witness.take(5)) apply(step, original)
        val saved = original.state
        val restored = NodeCaptureMode().create(generated, restoredState = saved)
        assertSame(saved, restored.state)
        assertEquals(saved.tick, restored.state.tick)
        assertEquals(saved.nextPacketSeq, restored.state.nextPacketSeq)
        assertEquals(saved.movesMade, restored.state.movesMade)
        for (step in generated.witness.drop(5)) {
            apply(step, original)
            apply(step, restored)
            assertEquals("divergence after restore at tick ${original.state.tick}", original.state, restored.state)
        }
        assertEquals(Outcome.WON, restored.state.outcome)
    }

    @Test
    fun `restore mid-flight resolves arrivals at the exact original ticks`() {
        val state = completeState(
            packets = listOf(
                NodeCapturePacket(1, 0, 2, NodeCaptureOwner.PLAYER, 5, 8),
                NodeCapturePacket(2, 1, 3, NodeCaptureOwner.RIVAL, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 3,
        )
        val original = controller(state)
        repeat(3) { original.step() }
        val restored = NodeCaptureMode().create(level(completeState()), restoredState = state)
        assertSame(state, restored.state)
        repeat(3) { restored.step() }
        assertEquals(original.state, restored.state)
        // The player packet weakened the neutral node 2 (strength 2 -> 1); the rival packet
        // captured the strength-zero node 3 for the rival.
        assertEquals(1, restored.state.nodes[2].strength)
        assertEquals(NodeCaptureOwner.NEUTRAL, restored.state.nodes[2].owner)
        assertEquals(NodeCaptureOwner.RIVAL, restored.state.nodes[3].owner)
        assertEquals(1, restored.state.nodes[3].strength)
    }

    @Test
    fun `rival decisions happen only on decision ticks and are recorded as rival changes`() {
        val controller = controller(completeState())
        val rivalChangesByTick = mutableMapOf<Int, List<NodeCaptureChange>>()
        for (i in 1..8) {
            val tick = controller.step()
            val rival = tick.changes.filter {
                (it is NodeCaptureChange.LinkCreated && it.byRival) ||
                    (it is NodeCaptureChange.LinkRemoved && it.byRival)
            }
            if (rival.isNotEmpty()) rivalChangesByTick[tick.state.tick] = rival
        }
        assertEquals(setOf(4, 8), rivalChangesByTick.keys)
        assertEquals(
            NodeCaptureChange.LinkCreated(1, 3, NodeCaptureOwner.RIVAL, byRival = true),
            rivalChangesByTick[4]!!.single(),
        )
        assertEquals(
            NodeCaptureChange.LinkCreated(1, 2, NodeCaptureOwner.RIVAL, byRival = true),
            rivalChangesByTick[8]!!.single(),
        )
    }

    @Test
    fun `rival play is deterministic and keeps the state valid`() {
        val generated = NodeCaptureGenerator().generate(seed = 13L, levelIndex = 1)
        val first = NodeCaptureMode().create(generated)
        val second = NodeCaptureMode().create(generated)
        for (i in 1..60) {
            val a = first.step()
            val b = second.step()
            assertEquals("step $i diverged", a, b)
            assertEquals(first.state, second.state)
            for (change in a.changes) {
                if (change is NodeCaptureChange.LinkCreated) {
                    assertTrue(change.byRival)
                    assertEquals(NodeCaptureOwner.RIVAL, change.owner)
                }
            }
        }
    }

    @Test
    fun `movesMade counts only accepted player dispatches`() {
        val state = completeState(
            links = listOf(NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER)),
        )
        val controller = controller(state)
        assertEquals(1, controller.dispatch(NodeCaptureAction.Launch(0, 1)).state.movesMade)
        assertEquals(1, controller.dispatch(NodeCaptureAction.Launch(0, 1)).state.movesMade) // rejected
        assertEquals(2, controller.dispatch(NodeCaptureAction.CancelLink(0, 2)).state.movesMade)
        assertEquals(2, controller.dispatch(NodeCaptureAction.CancelLink(0, 9)).state.movesMade) // rejected
        repeat(5) { controller.step() } // rival actions must not count
        assertEquals(2, controller.state.movesMade)
    }

    @Test
    fun `witness from a generated level wins through the real controller`() {
        val generated = NodeCaptureGenerator().generate(seed = 7L, levelIndex = 0)
        val controller = NodeCaptureMode().create(generated)
        for (step in generated.witness) apply(step, controller)
        assertEquals(Outcome.WON, controller.state.outcome)
    }
}
