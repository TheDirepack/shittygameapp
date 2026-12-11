package com.thedirepack.shittygameapp.modes.nodecapture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeCaptureRivalTest {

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
    ) = NodeCaptureState(
        edges = listOf(
            NodeCaptureEdge.of(0, 1), NodeCaptureEdge.of(0, 2), NodeCaptureEdge.of(0, 3),
            NodeCaptureEdge.of(1, 2), NodeCaptureEdge.of(1, 3), NodeCaptureEdge.of(2, 3),
        ),
        nodes = nodes,
        links = links,
    )

    @Test
    fun `rival launches from its strongest source toward the weakest target`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
        )
        assertEquals(NodeCaptureAction.Launch(1, 3), NodeCaptureRival.decide(state))
    }

    @Test
    fun `rival decisions are a pure function of the state`() {
        val state = completeState()
        assertEquals(NodeCaptureRival.decide(state), NodeCaptureRival.decide(state))
        assertEquals(NodeCaptureRival.decide(state), NodeCaptureRival.decide(state.copy(tick = 99)))
    }

    @Test
    fun `rival skips taken routes and full slots`() {
        val linked = completeState(
            links = listOf(
                NodeCaptureLink(1, 0, NodeCaptureOwner.RIVAL),
                NodeCaptureLink(1, 2, NodeCaptureOwner.RIVAL),
                NodeCaptureLink(1, 3, NodeCaptureOwner.RIVAL),
            ),
        )
        // Every non-rival target is already linked and the only source has a full slot set:
        // no legal launch and no rival-owned target to cancel, so the rival waits.
        assertNull(NodeCaptureRival.decide(linked))
    }

    @Test
    fun `rival cancels a dead defensive link when no launch is legal`() {
        val state = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.RIVAL, 3),
                node(2, NodeCaptureOwner.RIVAL, 2),
                node(3, NodeCaptureOwner.RIVAL, 1),
            ),
            links = listOf(
                NodeCaptureLink(1, 0, NodeCaptureOwner.RIVAL),
                NodeCaptureLink(1, 2, NodeCaptureOwner.RIVAL),
                NodeCaptureLink(1, 3, NodeCaptureOwner.RIVAL),
                NodeCaptureLink(2, 0, NodeCaptureOwner.RIVAL),
            ),
        )
        // Node 2 is rival-owned, so link 1->2 only reinforces; it is the first rival-to-rival
        // link in (from, to) order. No non-rival target is free... node 0 is linked from 1 and
        // slots are full, so canceling the defensive link is the only legal action.
        assertEquals(NodeCaptureAction.CancelLink(1, 2), NodeCaptureRival.decide(state))
    }

    @Test
    fun `rival does nothing without rival nodes or links`() {
        val noRival = completeState(
            nodes = listOf(
                node(0, NodeCaptureOwner.PLAYER, 5),
                node(1, NodeCaptureOwner.PLAYER, 3),
                node(2, NodeCaptureOwner.NEUTRAL, 2),
                node(3, NodeCaptureOwner.NEUTRAL, 0),
            ),
        )
        assertNull(NodeCaptureRival.decide(noRival))
    }

    @Test
    fun `rival only submits legal actions across generated play`() {
        val generator = NodeCaptureGenerator()
        for (seed in 1..30L) {
            val level = generator.generate(seed = seed, levelIndex = 0)
            var state = level.initialState
            for (i in 1..120) {
                val decision = NodeCaptureRival.decide(state)
                if (decision != null) {
                    val rejection = when (decision) {
                        is NodeCaptureAction.Launch ->
                            NodeCaptureRules.launchRejection(state, decision.from, decision.to, NodeCaptureOwner.RIVAL)
                        is NodeCaptureAction.CancelLink ->
                            NodeCaptureRules.cancelRejection(state, decision.from, decision.to, NodeCaptureOwner.RIVAL)
                    }
                    assertNull("seed $seed step $i submitted illegal action $decision", rejection)
                }
                state = NodeCaptureRules.advance(state) { NodeCaptureRival.decide(it) }.state
                if (state.outcome != com.thedirepack.shittygameapp.core.Outcome.RUNNING) break
            }
        }
    }

    @Test
    fun `rival policy remains stable across many generated positions`() {
        // A pure function of the state must give the same answer however often it is asked, and
        // its answers must never depend on the tick counter.
        val generator = NodeCaptureGenerator()
        for (seed in 100..130L) {
            val level = generator.generate(seed = seed, levelIndex = 2)
            var state = level.initialState
            for (i in 1..40) {
                val decision = NodeCaptureRival.decide(state)
                if (decision != null) {
                    assertEquals(decision, NodeCaptureRival.decide(state))
                    // movesMade never influences the policy, so the decision must be stable under it.
                    assertEquals(decision, NodeCaptureRival.decide(state.copy(movesMade = state.movesMade + 3)))
                }
                state = NodeCaptureRules.advance(state) { NodeCaptureRival.decide(it) }.state
                if (state.outcome != com.thedirepack.shittygameapp.core.Outcome.RUNNING) break
            }
        }
    }
}
