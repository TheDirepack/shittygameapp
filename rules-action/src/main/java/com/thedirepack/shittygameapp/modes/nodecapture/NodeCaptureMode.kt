package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.GameController
import com.thedirepack.shittygameapp.core.GameLevel
import com.thedirepack.shittygameapp.core.GameMode

/**
 * Node-capture mode: a local graph of nodes with owners, integer garrisons and directed routes.
 * Owned nodes produce on their cadence and active routes launch one unit per pulse while the
 * source holds more than one; packets resolve by launch sequence on integer arrival ticks.
 * The player wins by owning every node once the last rival packet has resolved.
 *
 * Restore semantics: a supplied [restoredState] is passed to the controller verbatim, including
 * its outcome, so resuming a saved game never diverges from the saved run.
 */
class NodeCaptureMode : GameMode<NodeCaptureState, NodeCaptureAction, NodeCaptureChange> {
    override val id: String = "node_capture"
    override val rulesVersion: Int = 1

    override fun create(
        level: GameLevel<NodeCaptureState, NodeCaptureAction>,
        restoredState: NodeCaptureState?,
    ): NodeCaptureController =
        NodeCaptureController(level, restoredState)
}
