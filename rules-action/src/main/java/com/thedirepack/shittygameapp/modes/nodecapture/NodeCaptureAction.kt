package com.thedirepack.shittygameapp.modes.nodecapture

/**
 * Player intents over domain ids (node ids), never screen coordinates.
 *
 * Both sides use the same action vocabulary; [NodeCaptureRival] emits these too, and the
 * controller applies rival actions only after the same legality validation as player actions.
 */
sealed interface NodeCaptureAction {
    /** Create a directed route [from] -> [to] along a map edge. */
    data class Launch(val from: Int, val to: Int) : NodeCaptureAction

    /** Remove the directed route [from] -> [to]; in-flight packets are not recalled. */
    data class CancelLink(val from: Int, val to: Int) : NodeCaptureAction
}

/** Stable rejection codes returned by [NodeCaptureController.dispatch]. */
const val NODE_CAPTURE_REJECTION_GAME_FINISHED = "GAME_FINISHED"
const val NODE_CAPTURE_REJECTION_UNKNOWN_NODE = "UNKNOWN_NODE"
const val NODE_CAPTURE_REJECTION_SELF_LINK = "SELF_LINK"
const val NODE_CAPTURE_REJECTION_SOURCE_NOT_OWNED = "SOURCE_NOT_OWNED"
const val NODE_CAPTURE_REJECTION_LINK_NOT_ADJACENT = "LINK_NOT_ADJACENT"
const val NODE_CAPTURE_REJECTION_LINK_EXISTS = "LINK_EXISTS"
const val NODE_CAPTURE_REJECTION_LINK_SLOTS_FULL = "LINK_SLOTS_FULL"
const val NODE_CAPTURE_REJECTION_LINK_NOT_FOUND = "LINK_NOT_FOUND"
const val NODE_CAPTURE_REJECTION_NOT_YOUR_LINK = "NOT_YOUR_LINK"
