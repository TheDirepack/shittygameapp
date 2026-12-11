package com.thedirepack.shittygameapp.modes.nodecapture

import com.thedirepack.shittygameapp.core.Outcome

/** What a single arriving packet did to its target node. */
enum class NodeCaptureArrivalResult {
    /** Friendly packet reinforced the node below its cap. */
    REINFORCED,

    /** Friendly packet arrived at a node already at cap and was absorbed. */
    ABSORBED_AT_CAP,

    /** Hostile packet reduced strength but did not neutralize or capture. */
    WEAKENED,

    /** Hostile packet brought an owned node to exactly zero; it became neutral. */
    NEUTRALIZED,

    /** Hostile packet arrived at a strength-zero node and captured it. */
    CAPTURED,
}

/**
 * Stable change records emitted by [NodeCaptureController.step]. Within one step they appear in
 * pipeline order: [TickAdvanced], [NodeProduced], [PacketLaunched], rival [LinkCreated]/
 * [LinkRemoved], [PacketArrived] (in launch-sequence order), and finally [OutcomeDecided].
 */
sealed interface NodeCaptureChange {
    /** First record of every non-terminal step; the tick that was completed. */
    data class TickAdvanced(val tick: Int) : NodeCaptureChange

    /** An owned node produced one unit on its cadence (never beyond cap). */
    data class NodeProduced(val nodeId: Int, val tick: Int, val strength: Int) : NodeCaptureChange

    /** An active link launched one unit on its source's cadence. */
    data class PacketLaunched(val packet: NodeCapturePacket) : NodeCaptureChange

    /** A route was created; [byRival] distinguishes the local rival's decisions. */
    data class LinkCreated(
        val from: Int,
        val to: Int,
        val owner: NodeCaptureOwner,
        val byRival: Boolean,
    ) : NodeCaptureChange

    /** A route was removed (rival decisions only; player cancels happen in dispatch). */
    data class LinkRemoved(val from: Int, val to: Int, val byRival: Boolean) : NodeCaptureChange

    /**
     * A packet resolved at its target. On NEUTRALIZED and CAPTURED the target changes owner and
     * [clearedOutgoingLinks] lists the target's outgoing links that were cleared as a result;
     * in-flight packets (including those launched by the lost source) are unaffected.
     */
    data class PacketArrived(
        val packet: NodeCapturePacket,
        val result: NodeCaptureArrivalResult,
        val clearedOutgoingLinks: List<NodeCaptureLink> = emptyList(),
    ) : NodeCaptureChange

    /** The outcome was decided in this step (win takes precedence over loss by construction). */
    data class OutcomeDecided(val outcome: Outcome) : NodeCaptureChange
}
