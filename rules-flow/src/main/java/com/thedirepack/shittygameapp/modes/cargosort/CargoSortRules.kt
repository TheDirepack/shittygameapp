package com.thedirepack.shittygameapp.modes.cargosort

import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.mechanics.transport.SynchronousTransportMechanic
import com.thedirepack.shittygameapp.mechanics.transport.TransportItem
import com.thedirepack.shittygameapp.mechanics.transport.TransportPath
import com.thedirepack.shittygameapp.mechanics.transport.TransportState
import java.lang.Math.floorMod

/**
 * Single canonical implementation of the cargo_sort rules: batch shape, release
 * decisions, tick resolution, and the win predicate. The controller and the generator
 * both drive this object, so a witness validated by the generator uses exactly the same
 * resolution the player gets.
 *
 * Tick resolution (one [CargoSortRules.advance] call):
 * 1. Move phase — delegated to the canonical `SynchronousTransportMechanic`: the loop is
 *    a looped path with one [TransportItem] per box ordered by slot, so the mechanic's
 *    change order is ascending from-slot order and a completely full ring rotates
 *    without duplication or collision.
 * 2. Deliver phase — receivers in stable list order consume a box that now sits on their
 *    slot when the color matches and their remaining demand is positive; a receiver
 *    consumes at most the one box on its slot per tick, exactly once.
 * 3. Outcome — WON when all queues are empty, the loop is empty, and every receiver has
 *    filled its demand. Per-color conservation (a state invariant) guarantees every
 *    in-flight box still has matching demand, so nothing can strand on the loop and
 *    there is no loss condition: a full but moving loop is not a failure.
 */
object CargoSortRules {

    private val TRANSPORT = SynchronousTransportMechanic()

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
        evaluateOutcome(state.loop, state.sources, state.receivers) == Outcome.WON

    /**
     * Canonical outcome evaluation over the projected parts. Evaluated before any state
     * copy is constructed, so a just-won body never passes through the RUNNING outcome
     * (the state invariant forbids a RUNNING body that already satisfies the win).
     */
    private fun evaluateOutcome(
        loop: List<CargoSortBox?>,
        sources: List<CargoSortSource>,
        receivers: List<CargoSortReceiver>,
    ): Outcome =
        if (sources.all { it.queue.isEmpty() } &&
            loop.all { it == null } &&
            receivers.all { it.delivered == it.demand }
        ) {
            Outcome.WON
        } else {
            Outcome.RUNNING
        }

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
        if (targets.any { state.loop[it] != null }) {
            return ReleaseDecision.Blocked(CargoSortRejection.ENTRANCE_BLOCKED)
        }
        return ReleaseDecision.Ready(source.id, batch, targets)
    }

    /**
     * Applies a [ReleaseDecision.Ready] atomically: mints one box id per released box,
     * fills the target slots, drops the batch from the source queue, and re-evaluates the
     * outcome. A release always puts boxes on the loop, so the outcome stays RUNNING in
     * practice; the evaluation is uniform with ticks.
     */
    fun applyRelease(state: CargoSortState, decision: ReleaseDecision.Ready): CargoSortState {
        val newLoop = state.loop.toMutableList()
        decision.batch.forEachIndexed { index, color ->
            newLoop[decision.targetSlots[index]] =
                CargoSortBox(id = "box-${state.nextBoxId + index + 1}", color = color)
        }
        val newSources = state.sources.map { source ->
            if (source.id == decision.sourceId) {
                source.copy(queue = source.queue.drop(decision.batch.size))
            } else {
                source
            }
        }
        return state.copy(
            loop = newLoop,
            sources = newSources,
            nextBoxId = state.nextBoxId + decision.batch.size,
            outcome = evaluateOutcome(newLoop, newSources, state.receivers),
        )
    }

    /**
     * Advances one tick of automatic work (move, then deliver, then outcome). A terminal
     * state is a documented no-op: the same state instance and no changes.
     *
     * Movement delegates to the canonical synchronous transport mechanic; the loop is a
     * looped path of one item per box ordered by slot, so its changes arrive in ascending
     * from-slot order and a full ring rotates as a whole.
     */
    fun advance(state: CargoSortState): Pair<CargoSortState, List<CargoSortChange>> {
        if (state.outcome != Outcome.RUNNING) return state to emptyList()
        val items = state.loop.mapIndexedNotNull { slot, box ->
            box?.let { TransportItem(id = it.id, payload = it.color, position = slot) }
        }
        val result = TRANSPORT.advance(
            TransportState(path = TransportPath(slotCount = state.loopSize, loop = true), items = items),
        )
        check(result.changes.size == items.size) { "transport refused the synchronous advance" }
        val colorById = items.associate { it.id to it.payload }
        val changes = ArrayList<CargoSortChange>()
        result.changes.forEach { change ->
            changes += CargoSortChange.Moved(
                fromSlot = change.fromPosition,
                toSlot = change.toPosition,
                color = colorById.getValue(change.itemId),
            )
        }
        val moved = MutableList<CargoSortBox?>(state.loopSize) { null }
        for (item in result.state.items) moved[item.position] = CargoSortBox(item.id, item.payload)
        var loop = moved.toList()
        var receivers = state.receivers
        for (receiver in state.receivers) {
            val box = loop[receiver.slot]
            if (box != null && box.color == receiver.color && remainingDemand(receiver) > 0) {
                loop = loop.toMutableList().also { it[receiver.slot] = null }
                receivers = receivers.map { current ->
                    if (current.id == receiver.id) current.copy(delivered = current.delivered + 1) else current
                }
                changes += CargoSortChange.Delivered(receiver.id, receiver.color)
            }
        }
        val next = state.copy(
            loop = loop,
            receivers = receivers,
            tick = state.tick + 1,
            outcome = evaluateOutcome(loop, state.sources, receivers),
        )
        return next to changes
    }
}
