package com.thedirepack.shittygameapp.modes.nodecapture

import org.junit.Assert.assertThrows
import org.junit.Test

class NodeCaptureStaleRestoreTest {
    @Test
    fun `completed tick must reject an already due packet`() {
        assertThrows(IllegalArgumentException::class.java) {
            NodeCaptureState(
                edges = listOf(NodeCaptureEdge.of(0, 1)),
                nodes = listOf(
                    NodeCaptureNode(0, NodeCaptureOwner.PLAYER, 2, 4, 10),
                    NodeCaptureNode(1, NodeCaptureOwner.RIVAL, 2, 4, 10),
                ),
                packets = listOf(NodeCapturePacket(1, 0, 1, NodeCaptureOwner.PLAYER, 2, 5)),
                tick = 5,
                nextPacketSeq = 2,
            )
        }
    }
}
