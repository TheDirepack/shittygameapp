package com.thedirepack.shittygameapp.modes.sandpits

/** What happens when a grain leaves the field through the bottom boundary. */
sealed interface GrainCollection {
    /** The grain is collected by [receiverId]; the receiver fill increments by one. */
    data class Collected(val receiverId: String) : GrainCollection

    /**
     * The grain cannot be collected (no mouth at the exit column, wrong color, or the matching
     * receiver is full) and is accounted as a declared loss. It never enters or affects a receiver.
     */
    data object DeclaredLoss : GrainCollection
}

/**
 * Decides whether an exiting grain is collected. This is the receiver/matching half of the
 * game-specific policy pair (the motion half lives in [GrainMotionPolicy]); it never mutates
 * state — the step resolver applies the returned decision atomically with the field update.
 */
fun interface ReceiverCollectionPolicy {
    fun onGrainExit(grainColor: Int, exitColumn: Int, receivers: List<PitReceiver>): GrainCollection

    companion object {
        /**
         * Compatible open mouths only: the first receiver whose mouth spans the exit column and
         * whose color matches with remaining capacity collects the grain; every other exit is a
         * declared loss. A wrong color never fills a receiver, and a full receiver never collects.
         */
        val COLOR_MATCH: ReceiverCollectionPolicy = ReceiverCollectionPolicy { color, exitColumn, receivers ->
            val receiver = receivers.firstOrNull { exitColumn >= it.mouthStart && exitColumn < it.mouthEnd }
            if (receiver != null && receiver.color == color && !receiver.isFull) {
                GrainCollection.Collected(receiver.id)
            } else {
                GrainCollection.DeclaredLoss
            }
        }
    }
}
