package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.Outcome
import java.lang.Math.floorMod

/**
 * Single canonical implementation of the cargo_sort rules: batch shape, release
 * decisions, tick resolution, and the win predicate. The controller and the generator
 * both drive this object, so a witness validated by the generator uses exactly the same
 * resolution the player gets.
 *
 * Tick resolution (one [CargoSortRules.advance] call):
 * 1. Move phase — every box rotates one slot forward synchronously, including a
 *    completely full ring; nothing can block the movement.
 * 2. Deliver phase — receivers in stable list order consume a box that now sits on their
 *    slot when the color matches and their remaining demand is positive; a receiver
 *    consumes at most the one box on its slot per tick, exactly once.
 * 3. Outcome — WON when all queues are empty, the loop is empty, and every receiver has
 *    filled its demand. Per-color conservation (a state invariant) guarantees every
 *    in-flight box still has matching demand, so nothing can strand on the loop and
 *    there is no loss condition: a full but moving loop is not a failure.
 */
object CargoSortRules {

    /**
     * The next releasable batch from [queue]: the maximal front run of equal colors
     * capped at [maxBatchSize]. Empty exactly when [queue] is empty.
     */
    fun nextBatch(queue: List<Int>, maxBatchSize: Int): List<Int> {
        require(maxBatchSize >= 1) { "maxBatchSize must be >= 1" }
        if (queue.isEmpty()) return emptyList()
        return queue.takeWhile { it == queue.first() }.take(maxBatchSize)
    }

    /**
     * Loop slots a batch of [batchSize] boxes occupies: the first box at [entranceSlot],
     * each following box one slot further behind the entrance (against the direction of
     * travel), so queue order equals arrival order at every receiver.
     */
    fun batchTargetSlots(entranceSlot: Int, batchSize: Int, loopSize: Int): List<Int> {
        require(batchSize in 0..loopSize) { "batchSize must be in 0..loopSize ($loopSize)" }
        return List(batchSize) { index -> floorMod(entranceSlot - index, loopSize) }
    }

    /** Demand of [receiver] that has not been filled yet. */
    fun remainingDemand(receiver: CargoSortReceiver): Int = receiver.demand - receiver.delivered

    /**
     * Win predicate: nothing queued, nothing in flight, every receiver filled. Given the
     * conservation invariant the last condition is implied by the first two, but it is
     * checked explicitly so the predicate stands on its own.
     */
    fun isWon(state: CargoSortState): Boolean =
        state.sources.all { it.queue.isEmpty() } &&
            state.slots.all { it == 0 } &&
            state.receivers.all { it.delivered == it.demand }

    /** Outcome of examining a release without applying it. */
    sealed interface ReleaseDecision {
        /** The batch may be released: [batch] onto [targetSlots] (parallel lists). */
        data class Ready(
            val sourceId: String,
            val batch: List<Int>,
            val targetSlots: List<Int>,
        ) : ReleaseDecision

        /** The release is rejected for [code]; the state must not change. */
        data class Blocked(val code: String) : ReleaseDecision
    }

    /**
     * Decides a release against [state] in the documented rejection order: UNKNOWN_SOURCE,
     * EMPTY_SOURCE, RECEIVER_SLOT_BLOCKED (a target slot is a fixed receiver — permanent,
     * since a batch never changes shape), ENTRANCE_BLOCKED (a target slot is occupied).
     */
    fun decideRelease(state: CargoSortState, sourceId: String): ReleaseDecision {
        val source = state.sources.firstOrNull { it.id == sourceId }
            ?: return ReleaseDecision.Blocked(CargoSortRejection.UNKNOWN_SOURCE)
        val batch = nextBatch(source.queue, state.maxBatchSize)
        if (batch.isEmpty()) return ReleaseDecision.Blocked(CargoSortRejection.EMPTY_SOURCE)
        val targets = batchTargetSlots(source.entranceSlot, batch.size, state.loopSize)
        val receiverSlots = state.receivers.map { it.slot }.toSet()
        if (targets.any { it in receiverSlots }) {
            return ReleaseDecision.Blocked(CargoSortRejection.RECEIVER_SLOT_BLOCKED)
        }
        if (targets.any { state.slots[it] != 0 }) {
            return ReleaseDecision.Blocked(CargoSortRejection.ENTRANCE_BLOCKED)
        }
        return ReleaseDecision.Ready(source.id, batch, targets)
    }

    /**
     * Applies a [ReleaseDecision.Ready] atomically: fills the target slots, drops the
     * batch from the source queue, and re-evaluates the outcome. A release always puts
     * boxes on the loop, so the outcome stays RUNNING in practice; the evaluation is
     * uniform with ticks.
     */
    fun applyRelease(state: CargoSortState, decision: ReleaseDecision.Ready): CargoSortState {
        val newSlots = state.slots.toMutableList()
        decision.batch.forEachIndexed { index, color ->
            newSlots[decision.targetSlots[index]] = color
        }
        val newSources = state.sources.map { source ->
            if (source.id == decision.sourceId) {
                source.copy(queue = source.queue.drop(decision.batch.size))
            } else {
                source
            }
        }
        return state.copy(slots = newSlots, sources = newSources).withEvaluatedOutcome()
    }

    /**
     * Advances one tick of automatic work (move, then deliver, then outcome). A terminal
     * state is a documented no-op: the same state instance and no changes.
     */
    fun advance(state: CargoSortState): Pair<CargoSortState, List<CargoSortChange>> {
        if (state.outcome != Outcome.RUNNING) return state to emptyList()
        val loopSize = state.loopSize
        val movedSlots = List(loopSize) { slot -> state.slots[floorMod(slot - 1, loopSize)] }
        val changes = ArrayList<CargoSortChange>()
        for (from in 0 until loopSize) {
            val color = state.slots[from]
            if (color != 0) changes += CargoSortChange.Moved(from, floorMod(from + 1, loopSize), color)
        }
        var slots = movedSlots
        var receivers = state.receivers
        for (receiver in state.receivers) {
            if (slots[receiver.slot] == receiver.color && remainingDemand(receiver) > 0) {
                slots = slots.toMutableList().also { it[receiver.slot] = 0 }
                receivers = receivers.map { current ->
                    if (current.id == receiver.id) current.copy(delivered = current.delivered + 1) else current
                }
                changes += CargoSortChange.Delivered(receiver.id, receiver.color)
            }
        }
        val next = state.copy(slots = slots, receivers = receivers, tick = state.tick + 1)
        return next.withEvaluatedOutcome() to changes
    }

    private fun CargoSortState.withEvaluatedOutcome(): CargoSortState =
        copy(outcome = if (isWon(this)) Outcome.WON else Outcome.RUNNING)
}
