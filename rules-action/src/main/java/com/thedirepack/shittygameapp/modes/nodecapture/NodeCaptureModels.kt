package com.thedirepack.shittygameapp.modes.nodecapture

/** Ticks a packet spends in flight after launch; integer arrival tick = launchTick + this. */
const val NODE_CAPTURE_TRAVEL_TICKS = 3

/** Maximum number of active outgoing directed links a single node may hold. */
const val NODE_CAPTURE_MAX_OUTGOING_LINKS = 3

/** The local rival submits one legal action every this many ticks. */
const val NODE_CAPTURE_RIVAL_DECISION_TICKS = 4

/** Owner of a node, a link or a packet. Packets are never launched by neutral parties. */
enum class NodeCaptureOwner {
    PLAYER,
    RIVAL,
    NEUTRAL,
}

/**
 * A graph node of the local map. Node ids equal their index in the state's node list.
 *
 * [strength] is the integer garrison, always within 0..[capacity]. Owned nodes (PLAYER/RIVAL)
 * always hold strength >= 1: a hostile resolution that reaches exactly zero neutralizes the node.
 * [productionCadence] is the number of ticks between production pulses; an owned node produces one
 * unit per pulse while below capacity. Neutral nodes never produce.
 */
data class NodeCaptureNode(
    val id: Int,
    val owner: NodeCaptureOwner,
    val strength: Int,
    val capacity: Int,
    val productionCadence: Int,
) {
    init {
        require(id >= 0) { "node id must be non-negative" }
        require(capacity >= 1) { "node capacity must be at least 1" }
        require(strength in 0..capacity) { "node strength must be in 0..capacity" }
        require(productionCadence >= 1) { "production cadence must be at least 1" }
        require(owner == NodeCaptureOwner.NEUTRAL || strength >= 1) {
            "owned nodes always hold strength >= 1"
        }
    }
}

/**
 * An undirected map edge between nodes [a] and [b], stored normalized with a < b. Directed links
 * (routes) may only be created along map edges, in either direction.
 */
data class NodeCaptureEdge(
    val a: Int,
    val b: Int,
) {
    init {
        require(a >= 0 && b >= 0 && a < b) { "edge endpoints must be non-negative and a < b" }
    }

    /** True when this edge permits a link between [x] and [y] in either direction. */
    fun connects(x: Int, y: Int): Boolean = (a == x && b == y) || (a == y && b == x)

    companion object {
        /** Normalizing factory: accepts the endpoints in any order and rejects self edges. */
        fun of(x: Int, y: Int): NodeCaptureEdge {
            require(x != y) { "self edges are not allowed" }
            return if (x < y) NodeCaptureEdge(x, y) else NodeCaptureEdge(y, x)
        }
    }
}

/**
 * An active outgoing directed link (route) from [from] to [to]. [owner] is the side that created
 * the link and always equals the current owner of the source node: links are cleared when their
 * source changes owner.
 */
data class NodeCaptureLink(
    val from: Int,
    val to: Int,
    val owner: NodeCaptureOwner,
) {
    init {
        require(from >= 0 && to >= 0 && from != to) { "link endpoints must differ" }
        require(owner != NodeCaptureOwner.NEUTRAL) { "links are owned by a player or the rival" }
    }
}

/**
 * One integer unit in flight. [seq] is the global launch sequence used to resolve simultaneous
 * arrivals; it is assigned from a monotonically increasing counter and never reused.
 *
 * Packets survive route cancellation and source loss: nothing recalls them after launch.
 */
data class NodeCapturePacket(
    val seq: Long,
    val from: Int,
    val to: Int,
    val owner: NodeCaptureOwner,
    val launchTick: Int,
    val arrivalTick: Int,
) {
    init {
        require(seq >= 1) { "packet sequence starts at 1" }
        require(from >= 0 && to >= 0 && from != to) { "packet endpoints must differ" }
        require(owner != NodeCaptureOwner.NEUTRAL) { "packets carry a player or rival unit" }
        require(launchTick >= 1) { "packets are only launched inside a step (tick >= 1)" }
        require(arrivalTick == launchTick + NODE_CAPTURE_TRAVEL_TICKS) {
            "arrivalTick must equal launchTick + NODE_CAPTURE_TRAVEL_TICKS"
        }
    }
}
