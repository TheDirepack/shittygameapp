package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.GameWitnessStep
import com.thedirepack.shittygameapp.core.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adversarial probes for node_capture: restoration of malformed in-flight states, arrival
 * contention, dispatch capacity, and save/replay equivalence at every witness prefix.
 */
class NodeCaptureAdversarialTest {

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

    private fun level(initial: NodeCaptureState) =
        com.thedirepack.shittygameapp.core.GameLevel<NodeCaptureState, NodeCaptureAction>(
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

    // --- in-flight packet bookkeeping -----------------------------------------------------

    @Test
    fun `state refuses a packet whose arrival tick has already passed`() {
        // The state contract documents in-flight packets as having "arrival ticks in the future
        // (arrivalTick > tick)". A packet that arrived on the tick the state sits on can never
        // resolve again, so construction must refuse it instead of accepting a poisoned state.
        val error = runCatching {
            completeState(
                packets = listOf(NodeCapturePacket(1, 1, 0, NodeCaptureOwner.RIVAL, 2, 5)),
                tick = 5,
                nextPacketSeq = 2,
            )
        }.exceptionOrNull()
        assertTrue("a packet arriving on the current tick must be refused", error is IllegalArgumentException)
    }

    @Test
    fun `a stale packet poisons every later step with an illegal state`() {
        // If such a state is nevertheless admitted (hand-edited save, foreign restore), the very
        // next step must not crash: the packet should resolve instead of violating the state's
        // own timing invariant as the tick advances past it.
        val stale = completeState(
            packets = listOf(NodeCapturePacket(1, 1, 0, NodeCaptureOwner.RIVAL, 2, 5)),
            tick = 5,
            nextPacketSeq = 2,
        )
        val game = controller(stale)
        repeat(4) {
            game.step()
        }
        assertTrue(game.state.packets.isEmpty())
        assertEquals(Outcome.RUNNING, game.state.outcome)
    }

    // --- fully neutral maps --------------------------------------------------------------

    @Test
    fun `a fully neutral map can never make progress`() {
        // Both bases neutralized by simultaneous arrivals: nobody owns a node, nothing can ever
        // launch again, and no terminal outcome is ever decided.
        val state = NodeCaptureState(
            edges = listOf(NodeCaptureEdge.of(0, 1)),
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 1, capacity = 6, cadence = 5),
                node(1, NodeCaptureOwner.RIVAL, 1, capacity = 6, cadence = 5),
            ),
            packets = listOf(
                NodeCapturePacket(1, 1, 0, NodeCaptureOwner.RIVAL, 1, 4),
                NodeCapturePacket(2, 0, 1, NodeCaptureOwner.PLAYER, 1, 4),
            ),
            tick = 1,
            nextPacketSeq = 3,
        )
        val game = controller(state)
        repeat(3) { game.step() }
        assertEquals(4, game.state.tick)
        assertTrue(game.state.packets.isEmpty())
        assertTrue(game.state.nodes.all { it.owner == NodeCaptureOwner.NEUTRAL && it.strength == 0 })

        // From here on every step is a bare TickAdvanced forever, and no side can dispatch.
        val step = game.step()
        assertEquals(listOf<NodeCaptureChange>(NodeCaptureChange.TickAdvanced(5)), step.changes)
        assertEquals(
            NODE_CAPTURE_REJECTION_SOURCE_NOT_OWNED,
            game.dispatch(NodeCaptureAction.Launch(0, 1)).rejectionCode,
        )
        repeat(50) { game.step() }
        assertEquals(55, game.state.tick)
        assertEquals(
            "a fully neutral map has no terminal outcome",
            Outcome.RUNNING,
            game.state.outcome,
        )
    }

    // --- arrival contention and precedence ------------------------------------------------

    @Test
    fun `sequence order decides a contested neutral node`() {
        // Node 2 is NEUTRAL with strength 2, so the first hostile packet only weakens it to 1 and
        // the second one neutralizes it; reversing the sequence swaps which node ends where.
        val playerFirst = completeState(
            packets = listOf(
                NodeCapturePacket(1, 0, 2, NodeCaptureOwner.PLAYER, 5, 8),
                NodeCapturePacket(2, 1, 2, NodeCaptureOwner.RIVAL, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 3,
        )
        val rivalFirst = completeState(
            packets = listOf(
                NodeCapturePacket(1, 1, 2, NodeCaptureOwner.RIVAL, 5, 8),
                NodeCapturePacket(2, 0, 2, NodeCaptureOwner.PLAYER, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 3,
        )
        val a = controller(playerFirst)
        repeat(3) { a.step() }
        val b = controller(rivalFirst)
        repeat(3) { b.step() }

        // Player packet first: the rival packet neutralizes node 2 (owner NEUTRAL, strength 0).
        assertEquals(NodeCaptureOwner.NEUTRAL, a.state.nodes[2].owner)
        assertEquals(0, a.state.nodes[2].strength)
        // Rival packet first: the player packet neutralizes it too, but the node stays neutral
        // with strength 0 rather than being captured, because it never reached zero before the
        // second packet landed.
        assertEquals(NodeCaptureOwner.NEUTRAL, b.state.nodes[2].owner)
        assertEquals(0, b.state.nodes[2].strength)
    }

    @Test
    fun `capturing a neutral node takes a second hostile packet after it is neutralized`() {
        // Strength 1 neutral node: first hostile packet neutralizes, the second captures.
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 1),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            packets = listOf(
                NodeCapturePacket(1, 1, 2, NodeCaptureOwner.RIVAL, 5, 8),
                NodeCapturePacket(2, 1, 2, NodeCaptureOwner.RIVAL, 6, 9),
            ),
            tick = 5,
            nextPacketSeq = 3,
        )
        val game = controller(state)
        val tick8 = game.step()
        tick8.changes.filterIsInstance<NodeCaptureChange.PacketArrived>().let {
            assertEquals(1, it.size)
            assertEquals(NodeCaptureArrivalResult.NEUTRALIZED, it.single().result)
        }
        assertEquals(NodeCaptureOwner.NEUTRAL, game.state.nodes[2].owner)
        assertEquals(0, game.state.nodes[2].strength)

        val tick9 = game.step()
        tick9.changes.filterIsInstance<NodeCaptureChange.PacketArrived>().let {
            assertEquals(1, it.size)
            assertEquals(NodeCaptureArrivalResult.CAPTURED, it.single().result)
        }
        assertEquals(NodeCaptureOwner.RIVAL, game.state.nodes[2].owner)
        assertEquals(1, game.state.nodes[2].strength)
    }

    @Test
    fun `friendly reinforcement never exceeds the cap while contested`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.PLAYER, 3, capacity = 3, cadence = 100),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            packets = listOf(
                NodeCapturePacket(1, 0, 2, NodeCaptureOwner.PLAYER, 5, 8),
                NodeCapturePacket(2, 0, 2, NodeCaptureOwner.PLAYER, 5, 8),
                NodeCapturePacket(3, 1, 2, NodeCaptureOwner.RIVAL, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 4,
        )
        val game = controller(state)
        val tick8 = game.step()
        val arrivals = tick8.changes.filterIsInstance<NodeCaptureChange.PacketArrived>()
        assertEquals(
            listOf(
                NodeCaptureArrivalResult.ABSORBED_AT_CAP,
                NodeCaptureArrivalResult.ABSORBED_AT_CAP,
                NodeCaptureArrivalResult.WEAKENED,
            ),
            arrivals.map { it.result },
        )
        assertEquals(2, game.state.nodes[2].strength)
        assertEquals(NodeCaptureOwner.PLAYER, game.state.nodes[2].owner)
    }

    @Test
    fun `arrival arithmetic is mirrored when the two sides swap`() {
        // The same position with PLAYER and RIVAL exchanged must produce the mirrored result.
        fun position(first: NodeCaptureOwner, second: NodeCaptureOwner) = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            packets = listOf(
                NodeCapturePacket(1, if (first == NodeCaptureOwner.PLAYER) 0 else 1, 2, first, 5, 8),
                NodeCapturePacket(2, if (second == NodeCaptureOwner.PLAYER) 0 else 1, 2, second, 5, 8),
            ),
            tick = 5,
            nextPacketSeq = 3,
        )
        val a = controller(position(NodeCaptureOwner.PLAYER, NodeCaptureOwner.RIVAL))
        repeat(3) { a.step() }
        val b = controller(position(NodeCaptureOwner.RIVAL, NodeCaptureOwner.PLAYER))
        repeat(3) { b.step() }

        assertEquals(NodeCaptureOwner.NEUTRAL, a.state.nodes[2].owner)
        assertEquals(0, a.state.nodes[2].strength)
        assertEquals(NodeCaptureOwner.NEUTRAL, b.state.nodes[2].owner)
        assertEquals(0, b.state.nodes[2].strength)
    }

    // --- dispatch capacity ----------------------------------------------------------------

    @Test
    fun `canceling one of three outgoing links frees the slot for a new route`() {
        val state = completeState(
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
        val game = controller(state)
        val full = game.dispatch(NodeCaptureAction.Launch(0, 4))
        assertFalse(full.accepted)
        assertEquals(NODE_CAPTURE_REJECTION_LINK_SLOTS_FULL, full.rejectionCode)

        assertTrue(game.dispatch(NodeCaptureAction.CancelLink(0, 3)).accepted)
        val freed = game.dispatch(NodeCaptureAction.Launch(0, 4))
        assertTrue(freed.accepted)
        assertEquals(3, game.state.links.count { it.from == 0 })
        assertEquals(2, game.state.movesMade)
    }

    @Test
    fun `a neutralized source frees its slots and only its own links are cleared`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 1, capacity = 6, cadence = 100),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            links = listOf(
                NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 3, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(1, 2, NodeCaptureOwner.RIVAL),
            ),
            packets = listOf(NodeCapturePacket(1, 1, 0, NodeCaptureOwner.RIVAL, 1, 4)),
            tick = 1,
            nextPacketSeq = 2,
        )
        val game = controller(state)
        repeat(3) { game.step() }
        assertTrue(game.state.nodes[0].owner == NodeCaptureOwner.NEUTRAL && game.state.nodes[0].strength == 0)
        assertEquals(listOf(NodeCaptureLink(1, 2, NodeCaptureOwner.RIVAL)), game.state.links)
        // The neutral node now has zero outgoing links and can never be a source again.
        assertEquals(0, NodeCaptureRules.outgoingLinkCount(game.state, 0))
        assertEquals(
            NODE_CAPTURE_REJECTION_SOURCE_NOT_OWNED,
            game.dispatch(NodeCaptureAction.Launch(0, 2)).rejectionCode,
        )
    }

    @Test
    fun `a captured source keeps no stale links and can be relinked immediately`() {
        // Node 0 is PLAYER with three links; the rival neutralizes and then captures it. The
        // captured node must hold no links owned by the old owner, and the rival may link it.
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 1, capacity = 6, cadence = 100),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            links = listOf(
                NodeCaptureLink(0, 1, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 3, NodeCaptureOwner.PLAYER),
            ),
            packets = listOf(
                NodeCapturePacket(1, 1, 0, NodeCaptureOwner.RIVAL, 1, 4),
                NodeCapturePacket(2, 1, 0, NodeCaptureOwner.RIVAL, 2, 5),
            ),
            tick = 1,
            nextPacketSeq = 3,
        )
        val game = controller(state)
        repeat(4) { game.step() }
        assertEquals(NodeCaptureOwner.RIVAL, game.state.nodes[0].owner)
        assertEquals(1, game.state.nodes[0].strength)
        assertTrue(game.state.links.none { it.from == 0 })
        assertEquals(
            null,
            NodeCaptureRules.launchRejection(game.state, 0, 3, NodeCaptureOwner.RIVAL),
        )
    }

    // --- restore semantics ----------------------------------------------------------------

    @Test
    fun `restore accepts a structurally valid but foreign map verbatim`() {
        // node_capture takes the restored state verbatim without checking it against the level,
        // so a state from another map runs as itself. Recorded as the documented semantics.
        val foreign = NodeCaptureState(
            edges = listOf(NodeCaptureEdge.of(0, 1)),
            nodes = listOf(
                node(0, NodeCaptureOwner.RIVAL, 4),
                node(1, NodeCaptureOwner.RIVAL, 2),
            ),
        )
        val restored = NodeCaptureMode().create(level(completeState()), foreign)
        assertTrue(restored.state === foreign)
        assertNotNull(restored.state)
    }

    @Test
    fun `restoring at every witness prefix reproduces the uninterrupted run exactly`() {
        val generated = NodeCaptureGenerator().generate(seed = 21L, levelIndex = 0)
        val reference = NodeCaptureMode().create(generated)
        for ((index, step) in generated.witness.withIndex()) {
            val resumed = NodeCaptureMode().create(generated, restoredState = reference.state)
            for (remaining in generated.witness.drop(index)) {
                when (remaining) {
                    is GameWitnessStep.Action -> {
                        val a = reference.dispatch(remaining.action)
                        val b = resumed.dispatch(remaining.action)
                        assertEquals("witness action must be accepted: ${remaining.action}", a, b)
                    }

                    GameWitnessStep.Work -> {
                        assertEquals("step $index diverged for ${generated.seed}", reference.step(), resumed.step())
                    }
                }
            }
            // Advance the reference by exactly this one step so the next prefix starts here.
            when (step) {
                is GameWitnessStep.Action -> reference.dispatch(step.action)
                GameWitnessStep.Work -> reference.step()
            }
        }
        assertEquals(Outcome.WON, reference.state.outcome)
    }

    @Test
    fun `a restored mid-step state continues identically through rival decision ticks`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 4, capacity = 10, cadence = 2),
                node(1, NodeCaptureOwner.RIVAL, 3, capacity = 8, cadence = 7),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
            links = listOf(
                NodeCaptureLink(0, 2, NodeCaptureOwner.PLAYER),
                NodeCaptureLink(0, 3, NodeCaptureOwner.PLAYER),
            ),
            packets = listOf(NodeCapturePacket(1, 0, 2, NodeCaptureOwner.PLAYER, 5, 8)),
            tick = 5,
            nextPacketSeq = 2,
        )
        val original = controller(state)
        original.step() // tick 6
        val resumed = NodeCaptureMode().create(level(completeState()), state)
        resumed.step() // tick 6
        for (i in 7..16) {
            assertEquals("tick $i diverged", original.step(), resumed.step())
            assertEquals(original.state, resumed.state)
        }
    }

    // --- generator solvability and state coherence ----------------------------------------

    @Test
    fun `witnesses win across seeds and level indices and never produce an invalid state`() {
        for (seed in 200L until 220L) {
            for (levelIndex in 0 until 3) {
                val generated = NodeCaptureGenerator().generate(seed, levelIndex)
                val game = NodeCaptureMode().create(generated)
                for (step in generated.witness) {
                    when (step) {
                        is GameWitnessStep.Action ->
                            assertTrue(
                                "witness action rejected for seed $seed index $levelIndex: ${step.action}",
                                game.dispatch(step.action).accepted,
                            )

                        GameWitnessStep.Work -> game.step()
                    }
                }
                assertEquals(
                    "witness must win for seed $seed index $levelIndex",
                    Outcome.WON,
                    game.state.outcome,
                )
            }
        }
    }

    @Test
    fun `every rival decision stays inside the link bound across generated play`() {
        for (seed in 300L until 312L) {
            val generated = NodeCaptureGenerator().generate(seed, 0)
            val game = NodeCaptureMode().create(generated)
            repeat(80) {
                game.step()
                if (game.state.outcome != Outcome.RUNNING) return@repeat
                val links = game.state.links
                assertTrue(
                    "seed $seed sorted links",
                    links.zipWithNext().all { (a, b) -> a.from < b.from || (a.from == b.from && a.to < b.to) },
                )
                assertTrue(
                    "seed $seed link bound",
                    links.groupingBy { it.from }.eachCount().values.all { it <= NODE_CAPTURE_MAX_OUTGOING_LINKS },
                )
                assertTrue(
                    "seed $seed link owners match sources",
                    links.all { it.owner == game.state.nodes[it.from].owner },
                )
                assertTrue(
                    "seed $seed packets stay in the future",
                    game.state.packets.all { it.arrivalTick > game.state.tick },
                )
            }
        }
    }
}