package com.thedirepack.shittygameapp.modes.nodecapture

/**
 * Deterministic local rival. The rival submits only legal actions: every candidate is checked
 * with the same rule helpers the controller uses for dispatch, so a decision is either a legal
 * action or null. The policy is a pure function of the state — no randomness, no hidden clocks.
 *
 * Policy, in order:
 * 1. Launch: among rival-owned sources with strength greater than one and a free link slot,
 *    strongest source first (ties by lower id), pick the weakest non-rival target it may legally
 *    link along a map edge (ties by lower id).
 * 2. Cancel: otherwise, when a rival link points at a rival node it only reinforces dead defense
 *    with no legal launch available; cancel the first such link in (from, to) order to free the
 *    slot.
 * 3. Otherwise do nothing.
 */
object NodeCaptureRival {

    fun decide(state: NodeCaptureState): NodeCaptureAction? {
        val sources = state.nodes
            .filter {
                it.owner == NodeCaptureOwner.RIVAL &&
                    it.strength > 1 &&
                    NodeCaptureRules.outgoingLinkCount(state, it.id) < NODE_CAPTURE_MAX_OUTGOING_LINKS
            }
            .sortedWith(compareByDescending<NodeCaptureNode> { it.strength }.thenBy { it.id })
        val targets = state.nodes
            .filter { it.owner != NodeCaptureOwner.RIVAL }
            .sortedWith(compareBy<NodeCaptureNode> { it.strength }.thenBy { it.id })

        for (source in sources) {
            for (target in targets) {
                if (target.id == source.id) continue
                if (NodeCaptureRules.launchRejection(state, source.id, target.id, NodeCaptureOwner.RIVAL) == null) {
                    return NodeCaptureAction.Launch(source.id, target.id)
                }
            }
        }

        val wasted = state.links.firstOrNull { link ->
            link.owner == NodeCaptureOwner.RIVAL && state.nodes[link.to].owner == NodeCaptureOwner.RIVAL
        }
        return wasted?.let { NodeCaptureAction.CancelLink(it.from, it.to) }
    }
}
